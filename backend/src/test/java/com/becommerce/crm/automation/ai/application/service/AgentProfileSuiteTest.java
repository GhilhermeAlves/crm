package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.Readiness;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SenderAgentFile;
import com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository.ChannelLink;
import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.becommerce.crm.automation.ai.domain.AgentSettings.AgentIntent;
import com.becommerce.crm.automation.ai.domain.AiAgentNotReadyException;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Fase 3.1: status com prontidão, "só em fluxos", versões e o formato sender.agent v1. */
class AgentProfileSuiteTest {

    private final UUID company = UUID.randomUUID();
    private final AgentProfileRepository profiles = mock(AgentProfileRepository.class);
    private final AgentSettingsRepository settings = mock(AgentSettingsRepository.class);
    private final AgentLabRepository lab = mock(AgentLabRepository.class);
    private final KnowledgeRepository knowledge = mock(KnowledgeRepository.class);
    private final AgentConfigRepository configs = mock(AgentConfigRepository.class);
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final AgentProfileService service = new AgentProfileService(profiles, settings, lab, knowledge, configs,
            mapper);

    private AgentProfile agent;

    @BeforeEach
    void setUp() {
        agent = new AgentProfile(UUID.randomUUID(), company, "Vendas", "desc", null, null, null, "Venda bem.",
                "ROBOS", "robo-01", "VENDAS", List.of(), List.of(), List.of(), false, null, null, false, false,
                null, null);
        when(profiles.findById(company, agent.id())).thenReturn(Optional.of(agent));
        when(settings.find(company, agent.id())).thenReturn(Optional.of(AgentSettings.defaults("RASCUNHO")));
        when(settings.metrics(any(), anyInt())).thenReturn(Map.of());
        AgentConfig config = AgentConfig.create(company, true, true, "prompt", null, null, null, 0, 1000);
        when(configs.findByCompanyId(company)).thenReturn(Optional.of(config));
        when(knowledge.countActiveDocuments(company)).thenReturn(1L);
    }

    @Test
    void cannotTurnOnWithoutChannelAndAnswers422Blockers() {
        when(profiles.findChannels(company)).thenReturn(List.of());

        assertThatThrownBy(() -> service.changeStatus(company, agent.id(), "LIGADO"))
                .isInstanceOf(AiAgentNotReadyException.class)
                .satisfies(e -> assertThat(((AiAgentNotReadyException) e).getBlockers()).containsExactly("NO_CHANNEL"));
        verify(settings, never()).updateStatus(any(), any(), any());
    }

    @Test
    void turnsOnWhenTheAgentHasAChannel() {
        when(profiles.findChannels(company)).thenReturn(List.of(
                new ChannelLink(UUID.randomUUID(), "Loja", "5511", "CONNECTED", "WHATSAPP", agent.id())));

        service.changeStatus(company, agent.id(), "ligado");

        verify(settings).updateStatus(company, agent.id(), "LIGADO");
    }

    @Test
    void onlyInFlowsNeedsNoChannelAndFreesTheNumbers() {
        when(profiles.findChannels(company)).thenReturn(List.of());

        service.changeStatus(company, agent.id(), "SO_EM_FLUXOS");

        verify(settings).updateStatus(company, agent.id(), "SO_EM_FLUXOS");
        verify(settings).unlinkChannels(company, agent.id());
    }

    @Test
    void defaultAgentMustStayOn() {
        AgentProfile def = new AgentProfile(UUID.randomUUID(), company, "Léo", null, null, null, null, "x", "ROBOS",
                null, "ATENDIMENTO", List.of(), List.of(), List.of(), false, null, null, true, true, null, null);
        when(profiles.findById(company, def.id())).thenReturn(Optional.of(def));

        assertThatThrownBy(() -> service.changeStatus(company, def.id(), "PAUSADO"))
                .isInstanceOf(AiAgentValidationException.class);
        assertThatThrownBy(() -> service.changeStatus(company, def.id(), "QUALQUER"))
                .isInstanceOf(AiAgentValidationException.class);
    }

    @Test
    void readinessSeparatesBlockersFromRecommendations() {
        when(profiles.findChannels(company)).thenReturn(List.of());

        Readiness r = service.readiness(company, agent.id());

        assertThat(r.blockers()).extracting("code").containsExactly("NO_CHANNEL", "EMPTY_INSTRUCTIONS", "AI_DISABLED");
        assertThat(r.blockers()).filteredOn(b -> !b.ok()).extracting("code").containsExactly("NO_CHANNEL");
        assertThat(r.recommendations()).filteredOn(b -> !b.ok()).extracting("code")
                .contains("NO_INTENTS", "NOT_TESTED");
        // 2 bloqueios ok + 1 recomendação ok (base de conhecimento) de 7.
        assertThat(r.readinessPercent()).isEqualTo(43);
    }

    @Test
    void forbiddenTopicsAreLimitedTo20() {
        List<String> topics = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            topics.add("assunto " + i);
        }
        AgentSettings s = settingsWith(topics, List.of());

        assertThatThrownBy(() -> AgentProfileService.validate(s)).isInstanceOf(AiAgentValidationException.class)
                .hasMessageContaining("20");
        assertThatThrownBy(() -> AgentProfileService.validate(settingsWith(List.of(), List.of("MARKETING"))))
                .isInstanceOf(AiAgentValidationException.class);
        assertThat(AgentProfileService.validate(settingsWith(Collections.nCopies(25, "política"), List.of("AGENDA")))
                .forbiddenTopics()).containsExactly("política");
    }

    @Test
    void exportUsesSenderAgentV1AndImportCreatesADraft() {
        AgentSettings s = new AgentSettings("LIGADO", null, "gpt-4o", new BigDecimal("0.70"), "Oi!", "FORMAL",
                "CURTAS", "SEGUIR_CANAL", 40, AgentSettings.BehaviorFlags.DEFAULT, "HORARIO_COMERCIAL_CONTA",
                "TRANSFERIR", 5, List.of("política"), 3, null, false, "coral", true, "marin", "normal",
                List.of(new AgentIntent("Preço", "Quer saber o preço", List.of("quanto custa?"), "Responda")),
                List.of("PAGAMENTOS"));
        when(settings.find(company, agent.id())).thenReturn(Optional.of(s));

        SenderAgentFile file = service.export(company, agent.id());

        assertThat(file.format()).isEqualTo("sender.agent");
        assertThat(file.version()).isEqualTo(1);
        assertThat(file.agent().model()).isEqualTo("gpt-4o");
        assertThat(file.agent().memory()).isEqualTo(40);
        assertThat(file.agent().forbiddenSubjects()).containsExactly("política");
        assertThat(file.agent().avatar()).isEqualTo("ROBOS:robo-01");
        assertThat(file.intentsWithSecretHeaders()).isEmpty();
        Map<String, Object> json = mapper.convertValue(file, new com.fasterxml.jackson.core.type.TypeReference<java.util.LinkedHashMap<String, Object>>() { });
        assertThat(json.keySet()).containsExactly("format", "version", "exportedAt", "agent", "references",
                "intentsWithSecretHeaders");

        when(profiles.findDefault(company)).thenReturn(Optional.of(agent));
        when(profiles.findChannels(company)).thenReturn(List.of());
        when(profiles.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service.importJson(company, file);

        ArgumentCaptor<AgentSettings> saved = ArgumentCaptor.forClass(AgentSettings.class);
        verify(settings).save(eq(company), any(), saved.capture());
        assertThat(saved.getValue().status()).isEqualTo("RASCUNHO");
        assertThat(saved.getValue().modelName()).isEqualTo("gpt-4o");
        assertThat(saved.getValue().businessHoursMode()).isEqualTo("HORARIO_COMERCIAL_CONTA");
        assertThat(saved.getValue().connectedAppCategories()).containsExactly("PAGAMENTOS");
    }

    @Test
    void importRejectsOtherFormats() {
        SenderAgentFile wrong = new SenderAgentFile("outro", 1, null, null, null, null);
        assertThatThrownBy(() -> service.importJson(company, wrong)).isInstanceOf(AiAgentValidationException.class);
        SenderAgentFile v2 = new SenderAgentFile("sender.agent", 2, null, null, null, null);
        assertThatThrownBy(() -> service.importJson(company, v2)).isInstanceOf(AiAgentValidationException.class);
    }

    @Test
    void everyUpdateRecordsAVersion() {
        when(profiles.findChannels(company)).thenReturn(List.of());
        when(profiles.save(any())).thenAnswer(inv -> inv.getArgument(0));
        UUID user = UUID.randomUUID();

        service.update(company, agent.id(), new com.becommerce.crm.automation.ai.application.dto.AgentDtos
                .AgentProfileRequest("Vendas 2", null, null, null, null, "x", "ROBOS", null, "VENDAS", null, null,
                null, null, null, null, null), user);

        verify(lab).addVersion(eq(company), eq(agent.id()), any(), eq(user));
    }

    private static AgentSettings settingsWith(List<String> forbidden, List<String> apps) {
        return new AgentSettings(null, null, null, null, null, null, null, null, 0, null, null, null, null,
                forbidden, null, null, false, null, false, null, null, List.of(), apps);
    }
}
