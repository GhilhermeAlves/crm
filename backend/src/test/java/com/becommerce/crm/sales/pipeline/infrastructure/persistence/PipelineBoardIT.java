package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.dto.BoardFilter;
import com.becommerce.crm.sales.pipeline.application.dto.BoardSort;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineSettings;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineSettings.StageSettings;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository.Row;
import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Quadro do funil no esquema real: ordem, numeração, filtros, prazo e isolamento. */
@Testcontainers
class PipelineBoardIT {

    private static final BoardFilter ALL = filter(null, false, BoardSort.POSITION);
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 10, 15, 0);

    private UUID company;
    private UUID contact;
    private UUID pipeline;
    private UUID first;
    private UUID second;
    private PipelineBoardRepositoryImpl board;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        company = RealSchemaDatabase.company("Empresa A");
        contact = UUID.randomUUID();
        RealSchemaDatabase.admin().update("INSERT INTO contacts (id, company_id, first_name, last_name, phone) "
                + "VALUES (?, ?, 'João', 'Araújo', '+55 (11) 98888-7777')", contact, company);
        pipeline = UUID.randomUUID();
        RealSchemaDatabase.admin().update("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, 'Vendas')",
                pipeline, company);
        TenantContext.setCompanyId(company);
        board = new PipelineBoardRepositoryImpl(RealSchemaDatabase.app());
        board.saveSettings(company, pipeline, new PipelineSettings("Vendas", 5, List.of(
                new StageSettings(null, "Novo", "#112233", 10, null),
                new StageSettings(null, "Proposta", null, 50, 0))));
        first = board.settings(company, pipeline).stages().get(0).id();
        second = board.settings(company, pipeline).stages().get(1).id();
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private static BoardFilter filter(String text, boolean stale, BoardSort sort) {
        return new BoardFilter(text, null, false, stale, null, null, sort);
    }

    private UUID deal(String title, int value, UUID stage, int daysInStage) {
        UUID id = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO opportunities (id, company_id, title, value, contact_id, pipeline_id, stage_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, company, title, value, contact, pipeline, stage, Timestamp.valueOf(now.minusDays(60)));
        board.assignNumber(company, id);
        board.place(company, id, stage, null, now.minusDays(daysInStage));
        return id;
    }

    private void close(UUID id, int daysAgo) {
        RealSchemaDatabase.admin().update("UPDATE opportunities SET status = 'WON', won_at = ? WHERE id = ?",
                Timestamp.valueOf(now.minusDays(daysAgo)), id);
    }

    private List<Row> rows(BoardFilter filter, int limit) {
        return board.find(company, pipeline, filter, now, now.minusDays(30), limit);
    }

    private List<UUID> ids(BoardFilter filter) {
        return rows(filter, 50).stream().map(row -> row.card().id()).toList();
    }

    @Test
    void cartaoTrazAUltimaMensagemDoClienteEANossa_soDoMesmoContato() {
        UUID id = deal("Implante", 100, first, 1);
        UUID channel = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_channels (id, company_id, type, provider, name, external_id)
                VALUES (?, ?, 'WHATSAPP', 'FAKE', 'WhatsApp', ?)
                """, channel, company, channel.toString());
        UUID conversation = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_conversations (id, company_id, channel_id, external_phone, contact_id)
                VALUES (?, ?, ?, '5511988887777', ?)
                """, conversation, company, channel, contact);
        message(conversation, channel, "INBOUND", now.minusDays(3));
        message(conversation, channel, "INBOUND", now.minusDays(2));
        message(conversation, channel, "OUTBOUND", now.minusDays(1));

        var card = rows(ALL, 50).stream().filter(r -> r.card().id().equals(id)).findFirst().orElseThrow().card();
        assertEquals(now.minusDays(2), card.lastInboundAt());
        assertEquals(now.minusDays(1), card.lastOutboundAt());

        RealSchemaDatabase.admin().update("UPDATE omnichannel_conversations SET contact_id = NULL WHERE id = ?",
                conversation);
        var without = rows(ALL, 50).stream().filter(r -> r.card().id().equals(id)).findFirst().orElseThrow().card();
        assertNull(without.lastInboundAt());
        assertNull(without.lastOutboundAt());
    }

    private void message(UUID conversation, UUID channel, String direction, LocalDateTime at) {
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_messages (id, company_id, conversation_id, channel_id, direction, body,
                    status, client_message_id, created_at)
                VALUES (gen_random_uuid(), ?, ?, ?, ?, 'Oi', 'SENT', gen_random_uuid(), ?)
                """, company, conversation, channel, direction, Timestamp.valueOf(at));
    }

    @Test
    void cartaoFicaOndeFoiSolto_eReferenciaPerdidaVaiParaOTopo() {
        UUID a = deal("A", 10, first, 0);
        UUID b = deal("B", 20, first, 0);
        UUID c = deal("C", 30, first, 0);
        assertEquals(List.of(c, b, a), ids(ALL));

        board.place(company, c, first, b, null);
        assertEquals(List.of(b, c, a), ids(ALL));
        board.place(company, b, first, a, null);
        assertEquals(List.of(c, a, b), ids(ALL));
        board.place(company, b, first, UUID.randomUUID(), null);
        assertEquals(List.of(b, c, a), ids(ALL));
        assertEquals(List.of(c, b, a), ids(filter(null, false, BoardSort.VALUE)));
    }

    @Test
    void seloDeParado_segueOPrazoDaEtapaOuODoFunil() {
        deal("No prazo", 10, first, 4);
        UUID late = deal("Parada", 10, first, 5);
        UUID neverLate = deal("Etapa sem prazo", 10, second, 90);

        for (Row row : rows(ALL, 50)) {
            assertEquals(row.card().id().equals(late), row.card().stale());
            assertEquals(row.column().equals(first.toString()) ? 1 : 0, row.stale());
        }
        assertEquals(List.of(late), ids(filter(null, true, BoardSort.POSITION)));
        assertTrue(ids(ALL).contains(neverLate));
    }

    @Test
    void totaisContamAColunaInteira_eConcluidasSaemDepoisDe30Dias() {
        deal("A", 10, first, 0);
        deal("B", 20, first, 0);
        UUID won = deal("Ganha", 100, second, 0);
        UUID old = deal("Ganha antiga", 100, second, 0);
        close(won, 29);
        close(old, 31);

        List<Row> page = rows(ALL, 1);
        Row open = page.stream().filter(r -> r.column().equals(first.toString())).findFirst().orElseThrow();
        assertEquals(2, open.total());
        assertEquals(30, open.value().intValue());
        assertEquals(List.of(won),
                page.stream().filter(r -> r.column().equals("WON")).map(r -> r.card().id()).toList());
        assertFalse(ids(ALL).contains(old));
    }

    @Test
    void buscaPorTituloClienteTelefoneENumero() {
        UUID a = deal("Implante 100%", 10, first, 0);
        UUID b = deal("Clareamento", 10, first, 0);

        assertEquals(List.of(a), ids(filter("IMPLANTE", false, BoardSort.POSITION)));
        assertEquals(List.of(a), ids(filter("100%", false, BoardSort.POSITION)));
        assertEquals(List.of(b), ids(filter("#2", false, BoardSort.POSITION)));
        assertEquals(List.of(b), ids(filter("2", false, BoardSort.POSITION)));
        assertEquals(2, ids(filter("joao araujo", false, BoardSort.POSITION)).size());
        assertEquals(2, ids(filter("98888-7777", false, BoardSort.POSITION)).size());
        assertTrue(ids(filter("_", false, BoardSort.POSITION)).isEmpty());
        assertTrue(ids(new BoardFilter(null, UUID.randomUUID(), false, false, null, null, BoardSort.POSITION))
                .isEmpty());
        assertEquals(2, ids(new BoardFilter(null, null, true, false, now.minusDays(60).toLocalDate(),
                now.minusDays(60).toLocalDate(), BoardSort.NEWEST)).size());
        assertTrue(ids(new BoardFilter(null, null, false, false, now.minusDays(59).toLocalDate(), null,
                BoardSort.CLOSE_DATE)).isEmpty());
    }

    @Test
    void numerosNaoSeRepetem_comCriacoesAoMesmoTempo() throws Exception {
        List<Callable<Void>> jobs = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            UUID id = deal("Oportunidade", 10, first, 0);
            jobs.add(() -> {
                TenantContext.setCompanyId(company);
                try {
                    board.assignNumber(company, id);
                } finally {
                    TenantContext.clear();
                }
                return null;
            });
        }
        try (var pool = Executors.newFixedThreadPool(6)) {
            for (var result : pool.invokeAll(jobs)) {
                result.get();
            }
        }
        List<Long> numbers = rows(ALL, 50).stream().map(row -> row.card().number()).toList();
        assertEquals(12, new HashSet<>(numbers).size());
    }

    @Test
    void configuracaoGuardaOrdemEPrazo_eOutraEmpresaNaoVe() {
        var current = board.settings(company, pipeline);
        assertEquals(5, current.staleDays());
        assertNull(current.stages().get(0).staleDays());
        assertEquals(0, current.stages().get(1).staleDays());
        board.saveSettings(company, pipeline, new PipelineSettings("Novo nome", null,
                List.of(current.stages().get(1), current.stages().get(0))));
        assertEquals(List.of(second, first), board.settings(company, pipeline).stages().stream()
                .map(StageSettings::id).toList());
        deal("A", 10, first, 0);

        TenantContext.setCompanyId(RealSchemaDatabase.company("Outra"));
        assertTrue(rows(ALL, 50).isEmpty());
    }
}
