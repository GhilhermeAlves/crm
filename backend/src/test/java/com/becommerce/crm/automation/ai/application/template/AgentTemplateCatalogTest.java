package com.becommerce.crm.automation.ai.application.template;

import com.becommerce.crm.automation.ai.application.dto.AgentDtos.TemplateView;
import com.becommerce.crm.automation.ai.application.service.AgentTemplateService;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog.Dependency;
import com.becommerce.crm.automation.ai.application.guardrail.AgentAppCategories;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AgentTemplateCatalogTest {

    @Test
    void hasSixteenTemplatesWithUniqueCodesAndValidCategories() {
        List<AgentTemplateCatalog.AgentTemplate> all = AgentTemplateCatalog.all();
        assertThat(all).hasSize(16);
        assertThat(new HashSet<>(all.stream().map(AgentTemplateCatalog.AgentTemplate::code).toList())).hasSize(16);
        assertThat(all).allSatisfy(t -> {
            assertThat(AgentProfile.CATEGORIES).contains(t.category());
            assertThat(AgentProfile.AVATAR_CATEGORIES).contains(t.avatarCategory());
            if (!"EMAIL".equals(t.category())) {
                assertThat(t.dependencies()).contains(Dependency.WHATSAPP);
            }
            assertThat(t.exampleConversation()).isNotEmpty();
            assertThat(t.rulesConversation()).isNotEmpty();
            assertThat(t.rulesSystem()).isNotEmpty();
            if ("EMAIL".equals(t.category())) {
                assertThat(t.rulesVoice()).as("agente de e-mail não tem regras de ligação").isEmpty();
            } else {
                assertThat(t.rulesVoice()).isNotEmpty();
            }
            if (t.nextTemplateCode() != null) {
                assertThat(AgentTemplateCatalog.find(t.nextTemplateCode())).isPresent();
            }
        });
    }

    @Test
    void everyTemplateComesWithTheIntentsOfItsRole() {
        for (AgentTemplateCatalog.AgentTemplate t : AgentTemplateCatalog.all()) {
            var intents = t.settings("RASCUNHO").intents();
            org.assertj.core.api.Assertions.assertThat(intents).as(t.code()).hasSizeGreaterThanOrEqualTo(3);
            org.assertj.core.api.Assertions.assertThat(intents).as(t.code())
                    .allMatch(i -> !i.examples().isEmpty() && i.action() != null);
        }
    }

    @Test
    void everyTemplateComesConfiguredForItsOwnRole() {
        List<AgentTemplateCatalog.AgentTemplate> all = AgentTemplateCatalog.all();
        assertThat(new HashSet<>(all.stream().map(t -> t.setup().agentName()).toList())).hasSize(16);
        assertThat(new HashSet<>(all.stream().map(t -> t.avatarId()).toList())).hasSize(16);
        assertThat(all).allSatisfy(t -> {
            AgentSettings s = t.settings(AgentSettings.RASCUNHO);
            assertThat(t.setup().agentName()).contains(" · ").hasSizeLessThanOrEqualTo(120);
            assertThat(t.description()).hasSizeLessThanOrEqualTo(500);
            assertThat(t.instructions()).contains("## Objetivo").contains("## Quando passar para a equipe");
            if (!"EMAIL".equals(t.category())) {
                assertThat(s.greetingMessage()).contains(AgentTemplateCatalog.COMPANY_VARIABLE);
            }
            assertThat(s.toneOfVoice()).isEqualTo("AMIGAVEL");
            assertThat(s.responseLength()).isEqualTo("EQUILIBRADAS");
            assertThat(s.languageMode()).isEqualTo("SEGUIR_CANAL");
            assertThat(s.memoryWindow()).isEqualTo(20);
            assertThat(s.typingWaitSeconds()).isEqualTo(10);
            assertThat(s.maxFallbackAttempts()).isEqualTo(1);
            assertThat(s.businessHoursMode()).isEqualTo("QUALQUER_HORA");
            assertThat(s.forbiddenTopics()).isNotEmpty().hasSizeLessThanOrEqualTo(AgentSettings.MAX_FORBIDDEN_TOPICS)
                    .allSatisfy(f -> assertThat(f).hasSizeLessThanOrEqualTo(200));
            assertThat(s.connectedAppCategories()).isNotEmpty()
                    .allSatisfy(a -> assertThat(AgentAppCategories.find(a)).isPresent());
            // Só marca na agenda quem tem a Agenda conectada.
            assertThat(s.behaviorFlags().canSchedule()).isEqualTo(s.connectedAppCategories().contains("AGENDA"));
            assertThat(s.behaviorFlags().replyWithAudio()).isFalse();
        });
    }

    @Test
    void evaIsTheEmailWriter() {
        AgentTemplateCatalog.AgentTemplate eva = AgentTemplateCatalog.find("email_campanhas").orElseThrow();
        assertThat(eva.category()).isEqualTo("EMAIL");
        assertThat(eva.setup().agentName()).isEqualTo("Eva · E-mail");
        assertThat(eva.settings("SO_EM_FLUXOS").intents()).hasSizeGreaterThanOrEqualTo(3);
        assertThat(eva.setup().greeting()).isNull();
        assertThat(eva.setup().flags().canSchedule()).isFalse();
    }

    @Test
    void schedulersCanScheduleAndSellersDoNot() {
        assertThat(flags("agenda_clinica").canSchedule()).isTrue();
        assertThat(flags("vendas_agendamento").canSchedule()).isTrue();
        assertThat(flags("vendas_sdr").canSchedule()).isFalse();
        assertThat(flags("cobranca_regua_asaas").canSchedule()).isFalse();
        assertThat(AgentTemplateCatalog.find("vendas_catalogo_loja").orElseThrow().setup().apps())
                .contains("VENDAS");
    }

    private static AgentSettings.BehaviorFlags flags(String code) {
        return AgentTemplateCatalog.find(code).orElseThrow().setup().flags();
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
