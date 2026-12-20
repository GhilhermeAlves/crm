package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AgentDtos.AgentProfileRequest;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.automation.ai.domain.AiAgentNotFoundException;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgentProfileServiceTest {

    private final UUID company = UUID.randomUUID();
    private final AgentProfileRepository repo = mock(AgentProfileRepository.class);
    private final AgentProfileService service = new AgentProfileService(repo);

    private AgentProfile profile(boolean isDefault, UUID next) {
        return new AgentProfile(UUID.randomUUID(), company, "Agente", null, null, null, null, null, "ROBOS", null,
                "VENDAS", List.of(), List.of(), List.of(), false, next, null, true, isDefault, null, null);
    }

    private static AgentProfileRequest request(UUID next) {
        return new AgentProfileRequest("Novo", "desc", null, null, null, "Seja breve", "PESSOAS", "pessoa-01",
                "VENDAS", null, null, null, null, next, null, null);
    }

    @Test
    void agentUsedByAnEmailCampaignCannotBeDeleted() {
        AgentProfile p = profile(false, null);
        UUID id = p.id();
        when(repo.findById(company, id)).thenReturn(java.util.Optional.of(p));
        when(repo.usedByEmailCampaign(company, id)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(company, id)).isInstanceOf(AiAgentValidationException.class)
                .hasMessageContaining("campanha");
        verify(repo, never()).delete(any(), any());
    }

    @Test
    void defaultAgentCannotBeDeletedOrDeactivated() {
        AgentProfile def = profile(true, null);
        when(repo.findById(company, def.id())).thenReturn(Optional.of(def));

        assertThatThrownBy(() -> service.delete(company, def.id())).isInstanceOf(AiAgentValidationException.class);
        assertThatThrownBy(() -> service.setActive(company, def.id(), false))
                .isInstanceOf(AiAgentValidationException.class);
        verify(repo, never()).delete(any(), any());
    }

    @Test
    void rejectsHandoffCycle() {
        AgentProfile a = profile(false, null);
        AgentProfile b = profile(false, a.id());
        when(repo.findById(company, a.id())).thenReturn(Optional.of(a));
        when(repo.findById(company, b.id())).thenReturn(Optional.of(b));

        // a -> b, mas b já aponta para a: ciclo.
        assertThatThrownBy(() -> service.update(company, a.id(), request(b.id())))
                .isInstanceOf(AiAgentValidationException.class);
    }

    @Test
    void rejectsInvalidCategoryAndUnknownTemplate() {
        assertThatThrownBy(() -> AgentProfileService.category("MARKETING"))
                .isInstanceOf(AiAgentValidationException.class);
        assertThat(AgentProfileService.category(null)).isEqualTo("ATENDIMENTO");
        assertThatThrownBy(() -> service.cloneTemplate(company, "nao_existe"))
                .isInstanceOf(AiAgentNotFoundException.class);
    }

    @Test
    void agentFromATemplateIsBornConfiguredForItsRole() {
        com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository settings =
                mock(com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository.class);
        AgentProfileService full = new AgentProfileService(repo, settings,
                mock(com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository.class),
                mock(com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository.class),
                mock(com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository.class),
                new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules());
        when(repo.findAll(company)).thenReturn(List.of());
        when(repo.findDefault(company)).thenReturn(Optional.of(mock(AgentProfile.class)));
        when(repo.findChannels(company)).thenReturn(List.of());
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        full.cloneTemplate(company, "agenda_clinica");

        org.mockito.ArgumentCaptor<AgentProfile> profile = org.mockito.ArgumentCaptor.forClass(AgentProfile.class);
        verify(repo).save(profile.capture());
        assertThat(profile.getValue().name()).isEqualTo("Clara · Recepção da clínica");
        org.mockito.ArgumentCaptor<com.becommerce.crm.automation.ai.domain.AgentSettings> saved =
                org.mockito.ArgumentCaptor.forClass(com.becommerce.crm.automation.ai.domain.AgentSettings.class);
        verify(settings).save(org.mockito.ArgumentMatchers.eq(company), any(), saved.capture());
        assertThat(saved.getValue().status()).isEqualTo("RASCUNHO");
        assertThat(saved.getValue().behaviorFlags().canSchedule()).isTrue();
        assertThat(saved.getValue().connectedAppCategories()).containsExactly("AGENDA", "CRM");
        assertThat(saved.getValue().greetingMessage()).contains("{{empresa}}");
    }

    @Test
    void firstAgentOfTheCompanyBecomesDefault() {
        when(repo.findDefault(company)).thenReturn(Optional.empty());
        when(repo.findChannels(company)).thenReturn(List.of());
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.create(company, request(null)).isDefault()).isTrue();
    }

    @Test
    void emailAgentNeedsTheCompanyMailNotAWhatsAppNumber() {
        com.becommerce.crm.masterdata.company.mail.CompanyMailService mail =
                mock(com.becommerce.crm.masterdata.company.mail.CompanyMailService.class);
        when(mail.isConfigured(company)).thenReturn(false);
        service.setMail(mail);
        AgentProfile eva = new AgentProfile(UUID.randomUUID(), company, "Eva", null, null, null, null, "Escreva.",
                "PESSOAS", null, "EMAIL", List.of(), List.of(), List.of(), false, null, null, true, false,
                null, null);
        when(repo.findById(company, eva.id())).thenReturn(Optional.of(eva));
        when(repo.findChannels(company)).thenReturn(List.of());

        var r = service.readiness(company, eva.id());

        assertThat(r.blockers()).extracting(i -> i.code()).contains("NO_MAIL").doesNotContain("NO_CHANNEL");
        assertThat(r.blockers()).filteredOn(b -> b.code().equals("NO_MAIL")).allMatch(b -> !b.ok());
        assertThat(r.recommendations()).extracting(i -> i.code()).contains("NO_INTENTS");
        assertThat(r.recommendations()).filteredOn(b -> b.code().equals("NO_GREETING")).allMatch(b -> b.ok());
    }

    @Test
    void emailTemplateIsBornOnlyInFlowsAndNeverDefault() {
        com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository settings =
                mock(com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository.class);
        AgentProfileService full = new AgentProfileService(repo, settings,
                mock(com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository.class),
                mock(com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository.class),
                mock(com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository.class),
                new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules());
        when(repo.findAll(company)).thenReturn(List.of());
        when(repo.findDefault(company)).thenReturn(Optional.empty());
        when(repo.findChannels(company)).thenReturn(List.of());
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        full.cloneTemplate(company, "email_campanhas");

        org.mockito.ArgumentCaptor<AgentProfile> profile = org.mockito.ArgumentCaptor.forClass(AgentProfile.class);
        verify(repo).save(profile.capture());
        assertThat(profile.getValue().isDefault()).isFalse();
        org.mockito.ArgumentCaptor<com.becommerce.crm.automation.ai.domain.AgentSettings> saved =
                org.mockito.ArgumentCaptor.forClass(com.becommerce.crm.automation.ai.domain.AgentSettings.class);
        verify(settings).save(org.mockito.ArgumentMatchers.eq(company), any(), saved.capture());
        assertThat(saved.getValue().status()).isEqualTo("SO_EM_FLUXOS");
    }
}
