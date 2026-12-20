package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.guardrail.AgentGuardrails;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import org.springframework.beans.factory.annotation.Autowired;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/**
 * Escolhe qual agente responde uma conversa de WhatsApp (Fase 3):
 * <ol>
 *   <li>o agente atual da conversa (definido por um handoff anterior);</li>
 *   <li>o agente vinculado ao número que recebeu a mensagem;</li>
 *   <li>o agente padrão da empresa;</li>
 *   <li>sem perfil nenhum: o {@link AgentConfig} legado, sem mudança.</li>
 * </ol>
 * Agentes inativos são pulados. Fase 3.1: pelo número e como padrão só atende quem
 * está LIGADO; "só em fluxos" atende apenas quando a conversa chega por handoff
 * (ou bloco de fluxo); a configuração completa (modelo, estilo e regras
 * invioláveis) é aplicada por {@link AgentGuardrails}. O chamador já está com o tenant setado. Toda
 * falha volta para o comportamento legado: roteamento nunca derruba a resposta.
 */
@Service
public class AgentRoutingService {

    private static final Logger log = LoggerFactory.getLogger(AgentRoutingService.class);

    private final AgentProfileRepository profiles;

    private AgentSettingsRepository settings;

    public AgentRoutingService(AgentProfileRepository profiles) {
        this.profiles = profiles;
    }

    @Autowired(required = false)
    public void setSettings(AgentSettingsRepository settings) {
        this.settings = settings;
    }

    public AgentConfig resolve(AgentConfig base, UUID companyId, UUID channelId, UUID conversationId) {
        try {
            Optional<AgentProfile> profile = active(companyId,
                    profiles.findConversationProfileId(companyId, conversationId))
                    .or(() -> active(companyId, channelId == null ? Optional.empty()
                            : profiles.findChannelProfileId(companyId, channelId)).filter(p -> on(companyId, p)))
                    .or(() -> profiles.findDefault(companyId).filter(AgentProfile::active)
                            .filter(p -> !p.isEmailAgent())
                            .filter(p -> on(companyId, p)));
            if (profile.isEmpty()) {
                return base;
            }
            AgentProfile p = profile.get();
            String nextName = p.nextAgentProfileId() == null ? null
                    : active(companyId, Optional.of(p.nextAgentProfileId())).map(AgentProfile::name).orElse(null);
            AgentConfig routed = p.applyTo(base, nextName);
            return settings == null ? routed : settings.find(companyId, p.id())
                    .map(s -> AgentGuardrails.apply(routed, s)).orElse(routed);
        } catch (RuntimeException e) {
            log.warn("Falha no roteamento de agente (company={}, conversation={}); usando o legado: {}",
                    companyId, conversationId, e.getMessage());
            return base;
        }
    }

    /** O agente concluiu: a conversa passa para o próximo do encadeamento. */
    public void handoff(UUID companyId, UUID conversationId, AgentConfig current) {
        if (current.getProfileId() == null) {
            return;
        }
        try {
            profiles.findById(companyId, current.getProfileId())
                    .map(AgentProfile::nextAgentProfileId)
                    .flatMap(next -> active(companyId, Optional.of(next)))
                    .ifPresent(next -> {
                        profiles.setConversationProfile(companyId, conversationId, next.id());
                        log.info("Handoff de agente (company={}, conversation={}, para={})",
                                companyId, conversationId, next.id());
                    });
        } catch (RuntimeException e) {
            log.warn("Falha no handoff de agente (company={}, conversation={}): {}",
                    companyId, conversationId, e.getMessage());
        }
    }

    /**
     * Horário de atendimento (Fase 3.1): devolve a ação configurada quando o agente
     * só atende no horário comercial da conta e agora está fora dele. Sem política
     * de horário cadastrada, o agente atende normalmente.
     */
    public Optional<String> outOfHoursAction(UUID companyId, AgentConfig agent, java.time.ZonedDateTime now) {
        if (agent.getOutOfHoursAction() == null || settings == null) {
            return Optional.empty();
        }
        try {
            return settings.businessHours(companyId).filter(h -> !h.isOpen(now))
                    .map(h -> agent.getOutOfHoursAction());
        } catch (RuntimeException e) {
            log.warn("Falha ao ler o horário comercial (company={}): {}", companyId, e.getMessage());
            return Optional.empty();
        }
    }

    /** Número e padrão: só LIGADO (sem a configuração completa, vale o is_active). */
    private boolean on(UUID companyId, AgentProfile p) {
        return settings == null || settings.find(companyId, p.id())
                .map(s -> AgentSettings.LIGADO.equals(s.status())).orElse(true);
    }

    private Optional<AgentProfile> active(UUID companyId, Optional<UUID> id) {
        // Agente de e-mail nunca atende WhatsApp, mesmo se alguém o vincular a um número.
        return id.flatMap(i -> profiles.findById(companyId, i)).filter(AgentProfile::active)
                .filter(p -> !p.isEmailAgent());
    }
}
