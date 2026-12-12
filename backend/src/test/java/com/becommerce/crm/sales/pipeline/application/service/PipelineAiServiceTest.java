package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.service.AiChatFailover;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityDetails;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineAiGuide;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineAiGuideRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineRepository;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import com.becommerce.crm.sales.playbook.application.dto.PlaybookItem;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide;
import com.becommerce.crm.sales.playbook.application.service.PlaybookService;
import com.becommerce.crm.sales.playbook.domain.PlaybookItemKind;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PipelineAiServiceTest {

    private final UUID company = UUID.randomUUID();
    private final UUID pipeline = UUID.randomUUID();
    private final OpportunityDetailsService details = mock(OpportunityDetailsService.class);
    private final PipelineAiGuideRepository guides = mock(PipelineAiGuideRepository.class);
    private final OmnichannelMessageRepository messages = mock(OmnichannelMessageRepository.class);
    private final AiChatFailover ai = mock(AiChatFailover.class);
    private final PlaybookService playbook = mock(PlaybookService.class);
    private final PipelineAiService service = new PipelineAiService(details, guides,
            mock(PipelineRepository.class), messages, ai, playbook);

    private OpportunityDetails deal(UUID conversationId) {
        var o = new OpportunityResponse(UUID.randomUUID(), company, "Implante", new BigDecimal("3500"),
                UUID.randomUUID(), pipeline, UUID.randomUUID(), "Avaliação", 40, null, null,
                OpportunityStatus.OPEN, null, null, null, null, LocalDateTime.now(), LocalDateTime.now());
        return new OpportunityDetails(o, null, List.of(
                new OpportunityDetails.TrailStage(UUID.randomUUID(), "Agendado", null, 20, null),
                new OpportunityDetails.TrailStage(UUID.randomUUID(), "Avaliação", null, 40, null)),
                List.of(), conversationId);
    }

    @Test
    void usaADocumentacaoEAEtapa_eSemConversaNaoLeMensagens() {
        var d = deal(null);
        when(details.details(company, d.opportunity().id(), false)).thenReturn(d);
        when(guides.find(company, pipeline)).thenReturn(Optional.of(
                new PipelineAiGuide("Na avaliação, enviar o orçamento no mesmo dia.", LocalDateTime.now())));
        when(ai.chat(any())).thenReturn(AiProvider.ChatResult.content("- Enviar o orçamento hoje."));

        var result = service.nextStep(company, UUID.randomUUID(), d.opportunity().id(), false);

        assertEquals("- Enviar o orçamento hoje.", result.suggestion());
        assertTrue(result.usedGuide());
        assertEquals(0, result.messages());
        verify(messages, never()).findRecentByConversation(any(), anyInt());
        var request = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(ai).chat(request.capture());
        String prompt = request.getValue().messages().get(1).content();
        assertTrue(prompt.contains("enviar o orçamento no mesmo dia"));
        assertTrue(prompt.contains("Agendado > Avaliação"));
        assertTrue(prompt.contains("Etapa atual: Avaliação"));
    }

    @Test
    void semDocumentacao_avisaNoPedido() {
        String prompt = PipelineAiService.prompt(deal(null), "", "", List.of());
        assertTrue(prompt.contains("Documentação do pipeline:\n(nenhuma)"));
        assertTrue(prompt.contains("Roteiro da Central de vendas (etapa atual):\n(nada escrito)"));
        assertFalse(prompt.contains("Observações"));
    }

    @Test
    void semDocumentacao_usaORoteiroDaCentralDeVendas() {
        var d = deal(null);
        UUID stage = d.opportunity().stageId();
        when(details.details(company, d.opportunity().id(), false)).thenReturn(d);
        when(guides.find(company, pipeline)).thenReturn(Optional.empty());
        when(playbook.guide(company, d.opportunity().id())).thenReturn(new SalesGuide("Avaliação", true,
                List.of(new SalesGuide.Step(UUID.randomUUID(), "Agendar a avaliação", true, false, null, null)),
                List.of(new PlaybookItem(UUID.randomUUID(), PlaybookItemKind.QUESTION, stage, null,
                                "Há quanto tempo percebeu a queda?", false, null, null),
                        new PlaybookItem(UUID.randomUUID(), PlaybookItemKind.OBJECTION, null, "Está caro",
                                "Mostrar o parcelamento.", false, null, null))));
        when(ai.chat(any())).thenReturn(AiProvider.ChatResult.content("- Agendar a avaliação."));

        var result = service.nextStep(company, UUID.randomUUID(), d.opportunity().id(), false);

        assertTrue(result.usedGuide());
        var request = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(ai).chat(request.capture());
        String prompt = request.getValue().messages().get(1).content();
        assertTrue(prompt.contains("- Há quanto tempo percebeu a queda?"));
        assertTrue(prompt.contains("- [pendente] Agendar a avaliação (obrigatório)"));
        assertTrue(prompt.contains("- Está caro: Mostrar o parcelamento."));
    }
}
