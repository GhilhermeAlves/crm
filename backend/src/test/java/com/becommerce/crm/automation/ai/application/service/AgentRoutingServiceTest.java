package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgentRoutingServiceTest {

    private final UUID company = UUID.randomUUID();
    private final UUID channel = UUID.randomUUID();
    private final UUID conversation = UUID.randomUUID();
    private final AgentProfileRepository repo = mock(AgentProfileRepository.class);
    private final AgentRoutingService service = new AgentRoutingService(repo);
    private final AgentConfig base = AgentConfig.create(company, true, true, "prompt legado", null, null, null, 0, 1000);

    private AgentProfile profile(String name, boolean active, boolean isDefault, UUID next) {
        return new AgentProfile(UUID.randomUUID(), company, name, null, null, null, null, "Seja breve.", "ROBOS",
                null, "VENDAS", List.of("regra"), List.of(), List.of(), false, next, null, active, isDefault,
                null, null);
    }

    @Test
    void usesTheChannelAgentWithItsHandoffTarget() {
        AgentProfile next = profile("Agenda", true, false, null);
        AgentProfile sdr = profile("SDR", true, false, next.id());
        when(repo.findConversationProfileId(company, conversation)).thenReturn(Optional.empty());
        when(repo.findChannelProfileId(company, channel)).thenReturn(Optional.of(sdr.id()));
        when(repo.findById(company, sdr.id())).thenReturn(Optional.of(sdr));
        when(repo.findById(company, next.id())).thenReturn(Optional.of(next));

        AgentConfig resolved = service.resolve(base, company, channel, conversation);

        assertThat(resolved.getProfileId()).isEqualTo(sdr.id());
        assertThat(resolved.getIdentity().name()).isEqualTo("SDR");
        assertThat(resolved.getHandoffTargetName()).isEqualTo("Agenda");
        assertThat(resolved.getBehavior().rules()).containsExactly("regra");
        assertThat(resolved.canAutoReply()).isTrue();
    }

    @Test
    void fallsBackToDefaultWhenChannelAgentIsInactive() {
        AgentProfile off = profile("Off", false, false, null);
        AgentProfile def = profile("Léo", true, true, null);
        when(repo.findConversationProfileId(company, conversation)).thenReturn(Optional.empty());
        when(repo.findChannelProfileId(company, channel)).thenReturn(Optional.of(off.id()));
        when(repo.findById(company, off.id())).thenReturn(Optional.of(off));
        when(repo.findDefault(company)).thenReturn(Optional.of(def));

        assertThat(service.resolve(base, company, channel, conversation).getProfileId()).isEqualTo(def.id());
    }

    @Test
    void withoutProfilesKeepsTheLegacyConfig() {
        when(repo.findConversationProfileId(any(), any())).thenReturn(Optional.empty());
        when(repo.findChannelProfileId(any(), any())).thenReturn(Optional.empty());
        when(repo.findDefault(company)).thenReturn(Optional.empty());

        assertThat(service.resolve(base, company, channel, conversation)).isSameAs(base);
    }

    @Test
    void repositoryFailureKeepsTheLegacyConfig() {
        when(repo.findConversationProfileId(any(), any())).thenThrow(new RuntimeException("db down"));
        assertThat(service.resolve(base, company, channel, conversation)).isSameAs(base);
    }

    @Test
    void handoffMovesConversationToNextActiveAgent() {
        AgentProfile next = profile("Agenda", true, false, null);
        AgentProfile sdr = profile("SDR", true, false, next.id());
        when(repo.findById(company, sdr.id())).thenReturn(Optional.of(sdr));
        when(repo.findById(company, next.id())).thenReturn(Optional.of(next));

        service.handoff(company, conversation, sdr.applyTo(base, "Agenda"));

        verify(repo).setConversationProfile(company, conversation, next.id());
    }

    @Test
    void legacyConfigNeverHandsOff() {
        service.handoff(company, conversation, base);
        verify(repo, never()).setConversationProfile(any(), any(), any());
    }

    @Test
    void onlyInFlowsAgentDoesNotAnswerTheNumberButAnswersAfterHandoff() {
        com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository settings =
                mock(com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository.class);
        service.setSettings(settings);
        AgentProfile flows = profile("Fluxos", true, false, null);
        AgentProfile def = profile("Léo", true, true, null);
        when(settings.find(company, flows.id())).thenReturn(Optional.of(
                com.becommerce.crm.automation.ai.domain.AgentSettings.defaults("SO_EM_FLUXOS")));
        when(settings.find(company, def.id())).thenReturn(Optional.of(
                com.becommerce.crm.automation.ai.domain.AgentSettings.defaults("LIGADO")));
        when(repo.findById(company, flows.id())).thenReturn(Optional.of(flows));
        when(repo.findDefault(company)).thenReturn(Optional.of(def));

        // Pelo número: "só em fluxos" não atende; cai no padrão.
        when(repo.findConversationProfileId(company, conversation)).thenReturn(Optional.empty());
        when(repo.findChannelProfileId(company, channel)).thenReturn(Optional.of(flows.id()));
        assertThat(service.resolve(base, company, channel, conversation).getProfileId()).isEqualTo(def.id());

        // Por handoff: atende, já com as regras invioláveis.
        when(repo.findConversationProfileId(company, conversation)).thenReturn(Optional.of(flows.id()));
        AgentConfig resolved = service.resolve(base, company, channel, conversation);
        assertThat(resolved.getProfileId()).isEqualTo(flows.id());
        assertThat(resolved.getBehavior().rules().get(0)).contains("EXCLUSIVAMENTE");
    }

    @Test
    void emailAgentNeverAnswersWhatsApp() {
        AgentProfile eva = new AgentProfile(UUID.randomUUID(), company, "Eva", null, null, null, null, "Escreva.",
                "PESSOAS", null, "EMAIL", List.of(), List.of(), List.of(), false, null, null, true, true,
                null, null);
        when(repo.findConversationProfileId(company, conversation)).thenReturn(Optional.of(eva.id()));
        when(repo.findChannelProfileId(company, channel)).thenReturn(Optional.of(eva.id()));
        when(repo.findById(company, eva.id())).thenReturn(Optional.of(eva));
        when(repo.findDefault(company)).thenReturn(Optional.of(eva));

        AgentConfig resolved = service.resolve(base, company, channel, conversation);

        assertThat(resolved.getProfileId()).isNull();
    }
}
