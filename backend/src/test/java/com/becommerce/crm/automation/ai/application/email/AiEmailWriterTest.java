package com.becommerce.crm.automation.ai.application.email;

import com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.service.AiChatFailover;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiEmailWriterTest {

    private final UUID companyId = UUID.randomUUID();
    private final UUID agentId = UUID.randomUUID();
    private final AgentProfileRepository profiles = mock(AgentProfileRepository.class);
    private final AgentSettingsRepository settings = mock(AgentSettingsRepository.class);
    private final AgentConfigRepository agentConfigs = mock(AgentConfigRepository.class);

    @Test
    void parsesPlainAndFencedJson() {
        assertThat(AiEmailWriter.parse("{\"assunto\":\"Oi\",\"corpo\":\"Texto\"}"))
                .isEqualTo(new EmailDraft("Oi", "Texto"));
        assertThat(AiEmailWriter.parse("```json\n{\"assunto\":\"Oi\",\"corpo\":\"Texto\"}\n```"))
                .isEqualTo(new EmailDraft("Oi", "Texto"));
    }

    @Test
    void missingFieldsOrGarbageFail() {
        assertThatThrownBy(() -> AiEmailWriter.parse("{\"assunto\":\"Oi\"}")).isInstanceOf(EmailDraftException.class);
        assertThatThrownBy(() -> AiEmailWriter.parse("não é json")).isInstanceOf(EmailDraftException.class);
        assertThatThrownBy(() -> AiEmailWriter.parse(null)).isInstanceOf(EmailDraftException.class);
    }

    @Test
    void cutsLongSubjectAndBody() {
        String longSubject = "a".repeat(300);
        String longBody = "b".repeat(9000);
        EmailDraft d = AiEmailWriter.parse("{\"assunto\":\"" + longSubject + "\",\"corpo\":\"" + longBody + "\"}");
        assertThat(d.subject()).hasSize(120);
        assertThat(d.body()).hasSize(4000);
    }

    @Test
    void promptCarriesObjectiveContextAndRules() {
        AgentProfile profile = new AgentProfile(agentId, companyId, "Eva", "Redatora", "Você é a Eva da {{empresa}}.",
                "Escrever e-mails", "amigável", "Seja breve", "ROBOS", null, "EMAIL", List.of(), List.of(),
                List.of(), false, null, null, true, false, null, null);
        when(profiles.findById(companyId, agentId)).thenReturn(Optional.of(profile));
        when(settings.find(companyId, agentId)).thenReturn(Optional.of(AgentSettings.defaults("SO_EM_FLUXOS")));
        when(agentConfigs.findByCompanyId(companyId)).thenReturn(Optional.of(
                AgentConfig.create(companyId, true, true, "prompt", "gpt-4o-mini", 0.5, 800, 0, 4000)));
        AiChatFailover ai = mock(AiChatFailover.class);
        when(ai.chat(any())).thenReturn(new AiProvider.ChatResult("{\"assunto\":\"A\",\"corpo\":\"B\"}", List.of()));
        AiEmailWriter writer = new AiEmailWriter(profiles, settings, agentConfigs, ai);
        EmailContext ctx = new EmailContext("Raquel", "Raquel Alves", "r@x.com", "Praia Clube",
                "Kit fim de ano · Orçamento enviado · R$ 1.200,00", List.of("cliente: quero 80 kits"),
                List.of("Chaveiro 3D · R$ 12,00"), null);

        EmailDraft draft = writer.write(companyId, agentId, "Retomar o orçamento", ctx);

        assertThat(draft).isEqualTo(new EmailDraft("A", "B"));
        ArgumentCaptor<AiProvider.ChatRequest> req = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(ai).chat(req.capture());
        String all = req.getValue().messages().stream().map(AiProvider.ChatMessage::content)
                .collect(Collectors.joining("\n"));
        assertThat(all).contains("Retomar o orçamento", "Raquel", "Orçamento enviado", "quero 80 kits",
                "Chaveiro 3D", "[INVIOLÁVEL]", "\"assunto\"", "Eva da Praia Clube", "Seja breve");
        assertThat(req.getValue().params().maxTokens()).isEqualTo(1200);
    }
}
