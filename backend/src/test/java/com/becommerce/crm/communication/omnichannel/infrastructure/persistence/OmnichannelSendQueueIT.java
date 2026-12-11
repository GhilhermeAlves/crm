package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.service.OmnichannelMessagePersister;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageAuthor;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import com.becommerce.crm.shared.tenant.datasource.TenantAwareDataSource;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regras da fila de envio no PostgreSQL real, com a migration V174: reserva única,
 * ordem por conversa, status sem regressão, espera restaurada na falha e a busca de
 * mensagens presas.
 */
@Testcontainers
class OmnichannelSendQueueIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("crm_it_send_queue")
            .withUsername("crm_superuser")
            .withPassword("crm_it_pass");

    static final UUID COMPANY = UUID.fromString("33333333-0000-0000-0000-000000000001");
    static final UUID OTHER_COMPANY = UUID.fromString("33333333-0000-0000-0000-000000000002");
    static final UUID CHANNEL = UUID.fromString("33333333-0000-0000-0000-000000000011");

    static HikariDataSource pool;
    static AnnotationConfigApplicationContext context;
    static JdbcTemplate admin;

    private OmnichannelMessageRepositoryImpl messages;
    private OmnichannelConversationRepositoryImpl conversations;
    private OmnichannelMessagePersister persister;
    private TransactionTemplate tx;
    private Conversation conversation;

    @Configuration
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = OmnichannelMessageJpaRepository.class)
    @Import({OmnichannelMessageRepositoryImpl.class, OmnichannelConversationRepositoryImpl.class,
            OmnichannelMessagePersister.class})
    static class JpaConfig {

        /** Os avisos às telas não fazem parte deste teste. */
        @Bean
        com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher realtime() {
            return (companyId, conversationId, change) -> { };
        }

        /** Os protocolos também não: têm testes próprios. */
        @Bean
        com.becommerce.crm.communication.omnichannel.application.service.TicketService tickets() {
            return org.mockito.Mockito.mock(
                    com.becommerce.crm.communication.omnichannel.application.service.TicketService.class);
        }

        @Bean
        DataSource dataSource() {
            return new TenantAwareDataSource(pool);
        }

        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
            LocalContainerEntityManagerFactoryBean bean = new LocalContainerEntityManagerFactoryBean();
            bean.setDataSource(dataSource);
            bean.setPackagesToScan(OmnichannelMessageJpaEntity.class.getPackageName());
            bean.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            return bean;
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }
    }

    @BeforeAll
    static void setupDatabase() throws Exception {
        try (Connection conn = postgres.createConnection("")) {
            ScriptUtils.executeSqlScript(conn, new ClassPathResource("omnichannel-rls-bootstrap.sql"));
            try (Statement st = conn.createStatement()) {
                st.execute("CREATE ROLE crm_app LOGIN PASSWORD 'crm_app_pass' NOSUPERUSER NOBYPASSRLS");
                // Colunas das migrations V088–V173 usadas pelas entidades.
                st.execute("""
                        ALTER TABLE omnichannel_channels ADD COLUMN ignore_groups BOOLEAN NOT NULL DEFAULT TRUE;
                        ALTER TABLE omnichannel_conversations
                            ADD COLUMN human_until TIMESTAMP, ADD COLUMN assignee_id UUID, ADD COLUMN queue_id UUID,
                            ADD COLUMN waiting_since TIMESTAMP, ADD COLUMN first_response_at TIMESTAMP,
                            ADD COLUMN snoozed_until TIMESTAMP, ADD COLUMN is_group BOOLEAN NOT NULL DEFAULT FALSE;
                        ALTER TABLE omnichannel_messages
                            ADD COLUMN sent_by VARCHAR(10), ADD COLUMN sender_name VARCHAR(120),
                            ADD COLUMN origin VARCHAR(10) NOT NULL DEFAULT 'SYSTEM';
                        CREATE TABLE followups (id UUID PRIMARY KEY, company_id UUID NOT NULL);
                        """);
                st.execute(new ClassPathResource("db/migration/V174__omnichannel_send_claim.sql")
                        .getContentAsString(StandardCharsets.UTF_8));
                st.execute("GRANT USAGE ON SCHEMA public, app TO crm_app");
                st.execute("GRANT ALL ON ALL TABLES IN SCHEMA public TO crm_app");
                st.execute("GRANT EXECUTE ON FUNCTION app.current_tenant_id() TO crm_app");
                for (UUID company : new UUID[]{COMPANY, OTHER_COMPANY}) {
                    st.execute("""
                            INSERT INTO companies (id, legal_name, trading_name, cnpj, email, phone,
                                address_zip_code, address_street, address_number, address_neighborhood,
                                address_city, address_state, address_country, plan, status,
                                max_users, max_storage_mb)
                            VALUES ('%1$s', 'Empresa', 'Empresa', right('%1$s', 18), '%1$s@crm.local', '0000-0000',
                                '00000-000', 'Rua Teste', '0', 'Centro', 'Sao Paulo', 'SP', 'Brasil',
                                'STARTER', 'ACTIVE', 10, 1024)
                            """.formatted(company));
                }
                st.execute("""
                        INSERT INTO omnichannel_channels (id, company_id, type, provider, name, external_id)
                        VALUES ('%s', '%s', 'WHATSAPP', 'FAKE', 'WhatsApp', 'espaco-a')
                        """.formatted(CHANNEL, COMPANY));
            }
        }
        admin = new JdbcTemplate(new org.springframework.jdbc.datasource.DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()));

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(postgres.getJdbcUrl());
        config.setUsername("crm_app");
        config.setPassword("crm_app_pass");
        config.setMaximumPoolSize(8);
        pool = new HikariDataSource(config);
        context = new AnnotationConfigApplicationContext(JpaConfig.class);
    }

    @AfterAll
    static void tearDown() {
        if (context != null) {
            context.close();
        }
        if (pool != null) {
            pool.close();
        }
    }

    @BeforeEach
    void setUp() {
        TenantContext.setCompanyId(COMPANY);
        messages = context.getBean(OmnichannelMessageRepositoryImpl.class);
        conversations = context.getBean(OmnichannelConversationRepositoryImpl.class);
        persister = context.getBean(OmnichannelMessagePersister.class);
        tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        conversation = conversations.save(Conversation.create(COMPANY, CHANNEL, null,
                "+55" + UUID.randomUUID().toString().substring(0, 12)));
    }

    @AfterEach
    void clean() {
        TenantContext.clear();
        admin.execute("DELETE FROM omnichannel_conversations");
    }

    private Message fromTeam(String body) {
        Message m = Message.createOutbound(COMPANY, conversation.getId(), CHANNEL, "espaco-a",
                conversation.getExternalPhone(), body, UUID.randomUUID());
        m.markSentBy(MessageAuthor.HUMAN);
        return persister.persistPending(m);
    }

    private MessageStatus statusOf(Message m) {
        return messages.findById(m.getId()).orElseThrow().getStatus();
    }

    @Test
    void reserva_soUmConsumidorConsegue() throws Exception {
        Message m = fromTeam("oi");
        Callable<Boolean> claim = () -> {
            TenantContext.setCompanyId(COMPANY);
            try {
                return persister.claimForSend(COMPANY, m.getId());
            } finally {
                TenantContext.clear();
            }
        };
        ExecutorService executor = Executors.newFixedThreadPool(6);
        try {
            int winners = 0;
            for (var f : executor.invokeAll(java.util.Collections.nCopies(6, claim))) {
                winners += f.get() ? 1 : 0;
            }
            assertEquals(1, winners);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void equipe_umaPorVezENaOrdem() {
        Message first = fromTeam("primeira");
        Message second = fromTeam("segunda");

        assertEquals(first.getId(), persister.claimNextFromTeam(COMPANY, conversation.getId()).orElseThrow().getId());
        assertTrue(persister.claimNextFromTeam(COMPANY, conversation.getId()).isEmpty(), "primeira ainda em envio");

        persister.markSent(first.getId(), conversation.getId(), "wamid-" + first.getId());
        assertEquals(second.getId(), persister.claimNextFromTeam(COMPANY, conversation.getId()).orElseThrow().getId());
    }

    @Test
    void status_naoRegride_eFalhaPodeVoltarParaAFila() {
        Message m = fromTeam("oi");
        String wamid = "wamid-" + m.getId();
        persister.markSent(m.getId(), conversation.getId(), wamid);

        assertTrue(update(wamid, MessageStatus.READ));
        assertFalse(update(wamid, MessageStatus.DELIVERED));
        assertFalse(update(wamid, MessageStatus.FAILED));
        assertEquals(MessageStatus.READ, statusOf(m));

        Message failed = fromTeam("falhou");
        persister.claimForSend(COMPANY, failed.getId());
        persister.markFailed(failed.getId(), conversation.getId(), "HTTP 500");
        assertTrue(persister.requeueFailed(COMPANY, failed.getId()));
        assertFalse(persister.requeueFailed(COMPANY, failed.getId()), "clique repetido");
        assertTrue(persister.claimForSend(COMPANY, failed.getId()), "reserva liberada");
    }

    private boolean update(String wamid, MessageStatus status) {
        return Boolean.TRUE.equals(tx.execute(s -> messages.updateStatusByExternalId(COMPANY, wamid, status, null)));
    }

    @Test
    void falhaDepoisDeAceita_restauraAEspera() {
        Message inbound = messages.save(Message.createInbound(COMPANY, conversation.getId(), CHANNEL,
                conversation.getExternalPhone(), "espaco-a", "Olá?", "wamid-in-" + conversation.getId()));
        conversation.touch(inbound.getCreatedAt(), true);
        conversations.save(conversation);
        Message reply = fromTeam("resposta");
        String wamid = "wamid-" + reply.getId();
        persister.markSent(reply.getId(), conversation.getId(), wamid);
        assertNull(conversations.findById(conversation.getId()).orElseThrow().getWaitingSince());

        assertTrue(update(wamid, MessageStatus.FAILED));
        tx.executeWithoutResult(s -> conversations.restoreWaitingAfterFailure(COMPANY, wamid));

        Conversation after = conversations.findById(conversation.getId()).orElseThrow();
        assertNotNull(after.getWaitingSince());
        assertNull(after.getFirstResponseAt());
    }

    @Test
    void presas_saoEncontradasSemContexto_eOutraEmpresaNaoAsAltera() {
        Message stuck = fromTeam("presa");
        Message recent = fromTeam("recente");
        admin.update("UPDATE omnichannel_messages SET updated_at = ? WHERE id = ?",
                LocalDateTime.now().minusMinutes(3), stuck.getId());

        TenantContext.setCompanyId(OTHER_COMPANY);
        assertFalse(persister.claimForSend(COMPANY, stuck.getId()), "RLS impede outra empresa");
        assertFalse(persister.expirePending(COMPANY, stuck.getId(), LocalDateTime.now(), "x"));

        TenantContext.clear();
        LocalDateTime now = LocalDateTime.now();
        var ids = new JdbcTemplate(context.getBean(DataSource.class)).queryForList(
                "SELECT message_id FROM app.omnichannel_stuck_messages(?, ?, 100)", UUID.class,
                now.minusMinutes(2), now.minusMinutes(5));
        assertTrue(ids.contains(stuck.getId()));
        assertFalse(ids.contains(recent.getId()));

        TenantContext.setCompanyId(COMPANY);
        assertTrue(persister.expirePending(COMPANY, stuck.getId(), now.minusMinutes(5), "A mensagem não saiu a tempo."));
        assertEquals(MessageStatus.FAILED, statusOf(stuck));
    }

    @Test
    void eco_reconheceMensagemAindaEmEnvio() {
        Message m = fromTeam("mesmo texto");
        LocalDateTime later = LocalDateTime.now().plusMinutes(1);
        assertTrue(messages.existsOutboundWithBodyAfter(conversation.getId(), "mesmo texto", later));
        persister.markSent(m.getId(), conversation.getId(), "wamid-" + m.getId());
        assertFalse(messages.existsOutboundWithBodyAfter(conversation.getId(), "mesmo texto", later));
    }
}
