package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import com.becommerce.crm.communication.omnichannel.application.dto.MediaStatus;
import com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository.MediaFile;
import com.becommerce.crm.communication.omnichannel.application.port.output.TemplateCatalog.RemoteTemplate;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider.TemplateMessage;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider.TemplateParameter;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppWebhookParser.MediaRef;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Arquivos e modelos aprovados no esquema real (V184 e V185), com isolamento entre empresas. */
@Testcontainers
class MediaAndTemplatesIT {

    private final LocalDateTime now = LocalDateTime.of(2026, 12, 10, 15, 0);

    private UUID company;
    private UUID channel;
    private UUID conversation;
    private UUID message;
    private MessageMediaRepositoryImpl media;
    private ChannelTemplateRepositoryImpl templates;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        company = RealSchemaDatabase.company("Empresa A");
        channel = UUID.randomUUID();
        conversation = UUID.randomUUID();
        message = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_channels (id, company_id, type, provider, name, external_id)
                VALUES (?, ?, 'WHATSAPP', 'META_CLOUD', 'WhatsApp', ?)
                """, channel, company, channel.toString());
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_conversations (id, company_id, channel_id, external_phone, status)
                VALUES (?, ?, ?, '5511999998888', 'OPEN')
                """, conversation, company, channel);
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_messages (id, company_id, conversation_id, channel_id, direction, body,
                    status, client_message_id)
                VALUES (?, ?, ?, ?, 'OUTBOUND', 'Oi', 'SENT', gen_random_uuid())
                """, message, company, conversation, channel);
        TenantContext.setCompanyId(company);
        media = new MessageMediaRepositoryImpl(RealSchemaDatabase.app());
        templates = new ChannelTemplateRepositoryImpl(RealSchemaDatabase.app());
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void arquivoRecebidoEGuardadoESoAbreNaPropriaEmpresa() {
        media.register(company, message, new MediaRef("m-1", "image/jpeg", "foto.jpg", 9L));
        assertEquals(MediaStatus.PENDING, media.find(company, message).orElseThrow().status());
        assertEquals("m-1", media.findProviderMediaId(company, message).orElseThrow());

        media.store(company, message, new MediaFile(new byte[]{1, 2}, "image/jpeg", null, null), null);

        var stored = media.find(company, message).orElseThrow();
        assertEquals(MediaStatus.STORED, stored.status());
        assertEquals("foto.jpg", stored.fileName());
        assertEquals(2L, stored.sizeBytes());
        assertArrayEquals(new byte[]{1, 2}, media.load(company, conversation, message).orElseThrow().data());
        assertTrue(media.load(company, UUID.randomUUID(), message).isEmpty());
        assertTrue(media.existsOutboundAfter(company, conversation, LocalDateTime.now().minusDays(1)));

        UUID other = RealSchemaDatabase.company("Empresa B");
        TenantContext.setCompanyId(other);
        assertTrue(media.load(company, conversation, message).isEmpty());
        assertTrue(media.load(other, conversation, message).isEmpty());
    }

    @Test
    void arquivoNaoGuardadoTambemEAnotado() {
        media.markStatus(company, message, MediaStatus.NO_SPACE);
        media.markStatus(company, message, MediaStatus.UNAVAILABLE);
        assertEquals(MediaStatus.UNAVAILABLE, media.find(company, message).orElseThrow().status());
    }

    @Test
    void listaDeModelosSoTrazOsAprovadosQueSabemosEnviar() {
        templates.replace(company, channel, List.of(
                new RemoteTemplate("retorno", "pt_BR", "UTILITY", "APPROVED", "Oi {{1}}", true),
                new RemoteTemplate("foto", "pt_BR", "MARKETING", "APPROVED", "Oi", false),
                new RemoteTemplate("novo", "pt_BR", "UTILITY", "PENDING", "Oi", true)), now);
        var first = templates.findApproved(company, channel);
        assertEquals(List.of("retorno"), first.stream().map(t -> t.name()).toList());
        assertEquals(List.of("1"), first.get(0).variables());

        templates.replace(company, channel, List.of(
                new RemoteTemplate("novo", "pt_BR", "UTILITY", "APPROVED", "Olá", true)), now);
        assertEquals(List.of("novo"), templates.findApproved(company, channel).stream().map(t -> t.name()).toList());
    }

    @Test
    void pedidoDeAtualizacaoEntraNaFilaDoJobESaiDepois() {
        assertEquals(null, templates.syncStatus(company, channel).state());
        templates.requestSync(company, channel, now);
        assertTrue(due(now.minusDays(1)));
        templates.finishSync(company, channel, null, now);
        assertFalse(due(now.minusDays(1)));
        assertTrue(due(now.plusSeconds(1)));
        assertEquals("DONE", templates.syncStatus(company, channel).state());
    }

    /** Consulta como o job: sem empresa no contexto. */
    private boolean due(LocalDateTime staleBefore) {
        TenantContext.clear();
        try {
            return RealSchemaDatabase.app().getJdbcTemplate().queryForList(
                    "SELECT channel_id FROM app.omnichannel_due_template_syncs(?, 1000)", UUID.class,
                    Timestamp.valueOf(staleBefore)).contains(channel);
        } finally {
            TenantContext.setCompanyId(company);
        }
    }

    @Test
    void modeloDaMensagemVoltaIgual() {
        var template = new TemplateMessage("retorno", "pt_BR",
                List.of(new TemplateParameter(null, "Ana"), new TemplateParameter("dia", "10h")));
        templates.attach(company, message, template);
        assertEquals(template, templates.findByMessage(company, message).orElseThrow());
        assertTrue(templates.findByMessage(company, UUID.randomUUID()).isEmpty());
    }
}
