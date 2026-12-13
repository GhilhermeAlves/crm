package com.becommerce.crm.automation.ai.application.template;

import com.becommerce.crm.automation.ai.application.dto.AgentDtos.TemplateView;
import com.becommerce.crm.automation.ai.application.service.AgentTemplateService;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog.Dependency;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AgentTemplateCatalogTest {

    @Test
    void hasFifteenTemplatesWithUniqueCodesAndValidCategories() {
        List<AgentTemplateCatalog.AgentTemplate> all = AgentTemplateCatalog.all();
        assertThat(all).hasSize(15);
        assertThat(new HashSet<>(all.stream().map(AgentTemplateCatalog.AgentTemplate::code).toList())).hasSize(15);
        assertThat(all).allSatisfy(t -> {
            assertThat(AgentProfile.CATEGORIES).contains(t.category());
            assertThat(AgentProfile.AVATAR_CATEGORIES).contains(t.avatarCategory());
            assertThat(t.dependencies()).contains(Dependency.WHATSAPP);
            assertThat(t.exampleConversation()).isNotEmpty();
            assertThat(t.rulesConversation()).isNotEmpty();
            assertThat(t.rulesSystem()).isNotEmpty();
            assertThat(t.rulesVoice()).isNotEmpty();
            if (t.nextTemplateCode() != null) {
                assertThat(AgentTemplateCatalog.find(t.nextTemplateCode())).isPresent();
            }
        });
    }

    @Test
    void statusDependsOnConnectedDependencies() {
        AgentTemplateService service = new AgentTemplateService(c -> EnumSet.of(Dependency.WHATSAPP, Dependency.AGENDA));
        List<TemplateView> views = service.list(UUID.randomUUID());

        TemplateView clinica = views.stream().filter(v -> v.code().equals("agenda_clinica")).findFirst().orElseThrow();
        assertThat(clinica.status()).isEqualTo(AgentTemplateService.READY);
        assertThat(clinica.nextTemplateName()).isEqualTo("Pesquisa CSAT/Google Review");

        TemplateView asaas = views.stream().filter(v -> v.code().equals("cobranca_regua_asaas")).findFirst().orElseThrow();
        assertThat(asaas.status()).isEqualTo(AgentTemplateService.MISSING);
        assertThat(asaas.dependencies()).anySatisfy(d -> {
            assertThat(d.code()).isEqualTo("ASAAS");
            assertThat(d.connected()).isFalse();
        });
    }
}
