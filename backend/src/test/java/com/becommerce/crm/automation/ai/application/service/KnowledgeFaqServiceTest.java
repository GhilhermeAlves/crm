package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.FaqItem;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.FaqSuggestionsResponse;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import com.becommerce.crm.automation.ai.domain.KnowledgeDocument;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeFaqServiceTest {

    private static final UUID COMPANY = UUID.randomUUID();
    private static final UUID AGENT = UUID.randomUUID();
    private static final UUID TOPIC = UUID.randomUUID();

    private final KnowledgeRepository knowledge = mock(KnowledgeRepository.class);
    private final AiChatFailover ai = mock(AiChatFailover.class);
    private final KnowledgeFaqService service = new KnowledgeFaqService(knowledge, ai, new ObjectMapper());

    private static KnowledgeDocument doc(String type, String content, String status) {
        return new KnowledgeDocument(UUID.randomUUID(), COMPANY, AGENT, "Tabela de preços", content, type, true,
                Instant.now(), TOPIC, null, status);
    }

    private static KnowledgeDocument faq(UUID agent, String question) {
        return new KnowledgeDocument(UUID.randomUUID(), COMPANY, agent, question, "resposta", "FAQ", true,
                Instant.now());
    }

    @Test
    void sugereSemRepetirPerguntaQueJaExisteNoAgente() {
        KnowledgeDocument d = doc("FILE", "Limpeza custa R$ 150,00. Pagamento em Pix ou cartão.", "READY");
        when(knowledge.findDocument(COMPANY, d.id())).thenReturn(Optional.of(d));
        when(knowledge.findDocuments(COMPANY)).thenReturn(List.of(d, faq(null, "Quais as formas de pagamento?")));
        when(ai.chat(any())).thenReturn(AiProvider.ChatResult.content("""
                Aqui está: {"faqs":[{"question":"Quanto custa a limpeza?","answer":"R$ 150,00."},
                {"question":"Quais as formas de pagamento","answer":"Pix ou cartão."},
                {"question":"","answer":"sem pergunta"}]}"""));

        FaqSuggestionsResponse r = service.suggest(COMPANY, null, d.id());

        assertThat(r.items()).singleElement().satisfies(s -> {
            assertThat(s.question()).isEqualTo("Quanto custa a limpeza?");
            assertThat(s.answer()).isEqualTo("R$ 150,00.");
        });
        assertThat(r.partial()).isFalse();
        verify(ai, times(1)).chat(any());
    }

    @Test
    void documentoGrandeLePoucasPartesEAvisa() {
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 40; i++) {
            big.append("Parágrafo ").append(i).append(' ').append("texto ".repeat(150)).append("\n\n");
        }
        KnowledgeDocument d = doc("TEXT", big.toString(), "READY");
        when(knowledge.findDocument(COMPANY, d.id())).thenReturn(Optional.of(d));
        when(knowledge.findDocuments(COMPANY)).thenReturn(List.of(d));
        when(ai.chat(any())).thenReturn(AiProvider.ChatResult.content("{\"faqs\":[]}"));

        FaqSuggestionsResponse r = service.suggest(COMPANY, null, d.id());

        assertThat(r.partial()).isTrue();
        verify(ai, times(KnowledgeFaqService.MAX_WINDOWS)).chat(any());
        assertThat(KnowledgeFaqService.windows(big.toString()))
                .allSatisfy(w -> assertThat(w.length()).isLessThanOrEqualTo(KnowledgeFaqService.WINDOW_CHARS));
    }

    @Test
    void naoGeraDeFaqNemDeSiteEmProcessamento() {
        KnowledgeDocument f = doc("FAQ", "texto", "READY");
        KnowledgeDocument site = doc("SITE", "", "PROCESSING");
        when(knowledge.findDocument(COMPANY, f.id())).thenReturn(Optional.of(f));
        when(knowledge.findDocument(COMPANY, site.id())).thenReturn(Optional.of(site));

        assertThatThrownBy(() -> service.suggest(COMPANY, null, f.id()))
                .isInstanceOf(AiAgentValidationException.class);
        assertThatThrownBy(() -> service.suggest(COMPANY, null, site.id()))
                .isInstanceOf(AiAgentValidationException.class);
        verify(ai, never()).chat(any());
    }

    @Test
    void salvaAsAprovadasNoMesmoAgenteEAssuntoSemDuplicar() {
        KnowledgeDocument d = doc("FILE", "conteúdo", "READY");
        when(knowledge.findDocument(COMPANY, d.id())).thenReturn(Optional.of(d));
        when(knowledge.findDocuments(COMPANY)).thenReturn(List.of(d, faq(AGENT, "Vocês abrem sábado?")));
        when(knowledge.saveDocument(any())).thenAnswer(i -> i.getArgument(0));

        var saved = service.save(COMPANY, d.id(), List.of(
                new FaqItem("Quanto custa a limpeza?", " R$ 150,00. "),
                new FaqItem("Vocês abrem sábado", "Sim."),
                new FaqItem("quanto custa a LIMPEZA", "repetida")));

        assertThat(saved).hasSize(1);
        ArgumentCaptor<KnowledgeDocument> captor = ArgumentCaptor.forClass(KnowledgeDocument.class);
        verify(knowledge).saveDocument(captor.capture());
        KnowledgeDocument created = captor.getValue();
        assertThat(created.sourceType()).isEqualTo("FAQ");
        assertThat(created.agentProfileId()).isEqualTo(AGENT);
        assertThat(created.topicId()).isEqualTo(TOPIC);
        assertThat(created.content()).isEqualTo("R$ 150,00.");
    }

    @Test
    void respostaForaDoFormatoNaoQuebra() {
        assertThat(service.parse("não sei")).isEmpty();
        assertThat(service.parse("{quebrado")).isEmpty();
        assertThat(service.parse(null)).isEmpty();
        assertThat(KnowledgeFaqService.normalize("  Qual o PREÇO?? ")).isEqualTo("qual o preco");
    }
}
