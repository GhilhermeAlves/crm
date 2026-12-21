package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.masterdata.company.application.service.CompanyModulesService;
import com.becommerce.crm.masterdata.company.domain.CompanyModule;
import com.becommerce.crm.masterdata.contact.application.port.in.ContactUseCase;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.sales.pipeline.application.dto.CreateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MarkLostRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MoveOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineResponse;
import com.becommerce.crm.sales.pipeline.application.dto.StageResponse;
import com.becommerce.crm.sales.pipeline.application.dto.UpdateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.in.PipelineUseCase;
import com.becommerce.crm.sales.pipeline.application.service.OpportunityReasonService;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide;
import com.becommerce.crm.sales.playbook.application.service.PlaybookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FunnelToolProviderTest {

    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final OmnichannelChannelRepository channels = mock(OmnichannelChannelRepository.class);
    private final PipelineUseCase pipelines = mock(PipelineUseCase.class);
    private final OpportunityUseCase opportunities = mock(OpportunityUseCase.class);
    private final OpportunityReasonService reasons = mock(OpportunityReasonService.class);
    private final CompanyModulesService modules = mock(CompanyModulesService.class);
    private final FunnelToolProvider provider = new FunnelToolProvider(conversations, channels,
            new ConversationContactResolver(mock(ContactRepository.class), mock(ContactUseCase.class)),
            pipelines, opportunities, reasons, modules);

    private final UUID companyId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();
    private final UUID pipelineId = UUID.randomUUID();
    private final StageResponse novo = stage("Novo", 1);
    private final StageResponse proposta = stage("Proposta enviada", 2);
    private final StageResponse reuniao = stage("Reunião marcada", 3);
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        Channel channel = Channel.create(companyId, ChannelType.WHATSAPP, ChannelProvider.EVOLUTION, "Canal", "ext",
                null, null);
        conversation = Conversation.create(companyId, channel.getId(), contactId, "5534999998888");
        when(conversations.findById(conversation.getId())).thenReturn(Optional.of(conversation));
        when(channels.findById(channel.getId())).thenReturn(Optional.of(channel));
        PipelineResponse pipeline = new PipelineResponse(pipelineId, companyId, "Vendas", null, true,
                List.of(novo, proposta, reuniao), null, null);
        when(pipelines.list(companyId)).thenReturn(List.of(pipeline));
        when(pipelines.getById(companyId, pipelineId)).thenReturn(pipeline);
        when(modules.isEnabled(companyId, CompanyModule.SALES)).thenReturn(true);
    }

    private StageResponse stage(String name, int order) {
        return new StageResponse(UUID.randomUUID(), pipelineId, name, null, order, 0, null, null);
    }

    private OpportunityResponse opportunity(StageResponse stage) {
        return new OpportunityResponse(UUID.randomUUID(), companyId, "Plano", null, contactId, pipelineId,
                stage.id(), stage.name(), 0, null, null, OpportunityStatus.OPEN, null, null, null, null, null, null);
    }

    private AgentToolSession session() {
        return new AgentToolSession(companyId, UUID.randomUUID(), conversation.getId(), contactId,
                conversation.getExternalPhone(), "Ana", UUID.randomUUID());
    }

    private String run(String tool, Map<String, Object> args) {
        return provider.execute(session(), new AiProvider.ToolCall("c1", tool, args));
    }

    private void openAt(StageResponse stage, OpportunityResponse open) {
        when(opportunities.search(companyId, OpportunityStatus.OPEN, null, contactId, null, null, 1))
                .thenReturn(stage == null ? List.of() : List.of(open));
    }

    @Test
    void soExisteComVendasLigadoEUmFunilComEtapas() {
        assertTrue(provider.isAvailable(mock(AgentConfig.class), session()));
        when(modules.isEnabled(companyId, CompanyModule.SALES)).thenReturn(false);
        assertFalse(provider.isAvailable(mock(AgentConfig.class), session()));
    }

    @Test
    void registraNegociacaoNoPrimeiroFunilComValorEObservacoes() {
        openAt(null, null);
        when(opportunities.create(eq(companyId), eq(pipelineId), any(), any())).thenReturn(opportunity(novo));

        String result = run(FunnelToolProvider.CREATE,
                Map.of("titulo", "Plano para 10 usuários", "valor", "1.500,00", "observacoes", "Precisa em março"));

        assertTrue(result.contains("Novo"));
        ArgumentCaptor<CreateOpportunityRequest> request = ArgumentCaptor.forClass(CreateOpportunityRequest.class);
        verify(opportunities).create(eq(companyId), eq(pipelineId), request.capture(), any());
        assertEquals(contactId, request.getValue().contactId());
        assertEquals(new BigDecimal("1500.00"), request.getValue().value());
        assertTrue(request.getValue().notes().contains("Precisa em março"));
    }

    @Test
    void naoDuplicaNegociacaoAberta() {
        openAt(proposta, opportunity(proposta));

        String result = run(FunnelToolProvider.CREATE, Map.of("titulo", "Plano"));

        assertTrue(result.contains("Proposta enviada"));
        verify(opportunities, never()).create(any(), any(), any(), any());
    }

    @Test
    void moveParaEtapaPeloNomeSemAcento() {
        OpportunityResponse open = opportunity(novo);
        openAt(novo, open);

        String result = run(FunnelToolProvider.MOVE, Map.of("etapa", "reuniao marcada", "motivo", "Quinta 10h"));

        assertTrue(result.contains("Reunião marcada"));
        ArgumentCaptor<MoveOpportunityRequest> request = ArgumentCaptor.forClass(MoveOpportunityRequest.class);
        verify(opportunities).move(eq(companyId), eq(open.id()), request.capture(), any());
        assertEquals(reuniao.id(), request.getValue().stageId());
        assertNull(request.getValue().direction());
        assertTrue(request.getValue().note().contains("Quinta 10h"));
    }

    @Test
    void etapaInexistenteDevolveAsEtapasDoFunil() {
        openAt(novo, opportunity(novo));

        String result = run(FunnelToolProvider.MOVE, Map.of("etapa", "Contrato"));

        assertTrue(result.contains("Novo → Proposta enviada → Reunião marcada"));
        verify(opportunities, never()).move(any(), any(), any(), any());
    }

    @Test
    void perdidaUsaMotivoDaListaQuandoONomeBate() {
        OpportunityResponse open = opportunity(proposta);
        openAt(proposta, open);
        UUID precoId = UUID.randomUUID();
        when(reasons.list(companyId, ReasonKind.LOST)).thenReturn(List.of(new OpportunityReason(precoId, "Preço")));

        run(FunnelToolProvider.LOSE, Map.of("motivo", "preco"));

        ArgumentCaptor<MarkLostRequest> request = ArgumentCaptor.forClass(MarkLostRequest.class);
        verify(opportunities).markLost(eq(companyId), eq(open.id()), request.capture(), any());
        assertEquals(precoId, request.getValue().reasonId());
    }

    @Test
    void semNegociacaoAbertaPedeParaRegistrarAntes() {
        openAt(null, null);

        String result = run(FunnelToolProvider.LOSE, Map.of("motivo", "Comprou de outro"));

        assertTrue(result.contains("registrar_oportunidade"));
        verify(opportunities, never()).markLost(any(), any(), any(), any());
    }

    @Test
    void valorInvalidoOuZeroFicaSemValor() {
        assertNull(AgentToolSupport.money("abc"));
        assertNull(AgentToolSupport.money(0));
        assertEquals(new BigDecimal("89.90"), AgentToolSupport.money(89.9));
        assertEquals(new BigDecimal("1500.00"), AgentToolSupport.money("R$ 1.500"));
        assertEquals(new BigDecimal("1.50"), AgentToolSupport.money("1.5"));
        assertFalse(AgentToolSupport.isThousands("1.50"));
    }

    @Test
    void atualizaTituloEValorDaNegociacaoAberta() {
        OpportunityResponse open = opportunity(novo);
        openAt(novo, open);

        String result = run(FunnelToolProvider.UPDATE,
                Map.of("titulo", "Lembrancinha dinossauro — 20 un.", "valor", 120, "observacoes", "Festa 10/01"));

        assertTrue(result.contains("atualizada"));
        ArgumentCaptor<UpdateOpportunityRequest> request = ArgumentCaptor.forClass(UpdateOpportunityRequest.class);
        verify(opportunities).update(eq(companyId), eq(open.id()), request.capture(), any());
        assertEquals("Lembrancinha dinossauro — 20 un.", request.getValue().title());
        assertEquals(new BigDecimal("120.00"), request.getValue().value());
        assertTrue(request.getValue().notes().contains("Festa 10/01"));
    }

    @Test
    void atualizarSemNadaParaMudarNaoChamaOServico() {
        openAt(novo, opportunity(novo));

        String result = run(FunnelToolProvider.UPDATE, Map.of());

        assertTrue(result.contains("Informe o que mudou"));
        verify(opportunities, never()).update(any(), any(), any(), any());
    }

    @Test
    void atualizarSemNegociacaoAbertaPedeParaRegistrarAntes() {
        openAt(null, null);

        String result = run(FunnelToolProvider.UPDATE, Map.of("valor", 120));

        assertTrue(result.contains("registrar_oportunidade"));
        verify(opportunities, never()).update(any(), any(), any(), any());
    }

    @Test
    void orientacaoMostraONegocioAbertoDaPessoa() {
        StageResponse novo = stage("Novo contato", 1);
        openAt(novo, opportunity(novo));

        String guidance = provider.guidance(mock(AgentConfig.class), session()).orElseThrow();

        assertTrue(guidance.contains("Negócio aberto desta pessoa: \"Plano\", etapa Novo contato"));
    }

    @Test
    void orientacaoSemNegocioAbertoNaoInventaContexto() {
        openAt(null, null);

        String guidance = provider.guidance(mock(AgentConfig.class), session()).orElseThrow();

        assertFalse(guidance.contains("Negócio aberto"));
    }

    private SalesGuide guideWith(SalesGuide.Step... steps) {
        return new SalesGuide("Novo contato", true, List.of(steps), List.of());
    }

    @Test
    void concluirPassoMarcaOPassoDaEtapaAtual() {
        PlaybookService playbook = mock(PlaybookService.class);
        provider.setPlaybooks(playbook);
        StageResponse novo = stage("Novo contato", 1);
        OpportunityResponse open = opportunity(novo);
        openAt(novo, open);
        UUID festa = UUID.randomUUID();
        UUID data = UUID.randomUUID();
        when(playbook.guide(companyId, open.id())).thenReturn(
                guideWith(new SalesGuide.Step(festa, "Saber se é festa ou empresa", true, false, null, null),
                        new SalesGuide.Step(data, "Anotar data de entrega e quantidade", true, false, null, null)),
                guideWith(new SalesGuide.Step(festa, "Saber se é festa ou empresa", true, true, null, null),
                        new SalesGuide.Step(data, "Anotar data de entrega e quantidade", true, false, null, null)));

        String result = run(FunnelToolProvider.STEP, Map.of("passo", "saber se e festa ou empresa"));

        verify(playbook).check(companyId, open.id(), festa, true, null);
        assertTrue(result.startsWith("Passo marcado: Saber se é festa ou empresa."));
        assertTrue(result.contains("Ainda pendentes: Anotar data de entrega e quantidade"));
    }

    @Test
    void passoDesconhecidoListaOsPassosSemMarcar() {
        PlaybookService playbook = mock(PlaybookService.class);
        provider.setPlaybooks(playbook);
        StageResponse novo = stage("Novo contato", 1);
        OpportunityResponse open = opportunity(novo);
        openAt(novo, open);
        when(playbook.guide(companyId, open.id())).thenReturn(guideWith(
                new SalesGuide.Step(UUID.randomUUID(), "Marcar a Reunião de briefing", true, false, null, null)));

        String result = run(FunnelToolProvider.STEP, Map.of("passo", "Enviar contrato"));

        verify(playbook, never()).check(any(), any(), any(), eq(true), any());
        assertTrue(result.contains("Marcar a Reunião de briefing (obrigatório)"));
    }

    @Test
    void moverComPassosPendentesExplicaSemDizerQueAvancou() {
        openAt(novo, opportunity(novo));
        when(opportunities.move(eq(companyId), any(), any(), any()))
                .thenThrow(new PipelineValidationException("Falta cumprir antes de avançar: Saber se é festa."));

        String result = run(FunnelToolProvider.MOVE, Map.of("etapa", "Proposta enviada"));

        assertTrue(result.contains("Ainda não deu para mover: Falta cumprir antes de avançar: Saber se é festa."));
        assertTrue(result.contains("concluir_passo"));
    }
}
