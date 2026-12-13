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
    void firstAgentOfTheCompanyBecomesDefault() {
        when(repo.findDefault(company)).thenReturn(Optional.empty());
        when(repo.findChannels(company)).thenReturn(List.of());
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.create(company, request(null)).isDefault()).isTrue();
    }
}
