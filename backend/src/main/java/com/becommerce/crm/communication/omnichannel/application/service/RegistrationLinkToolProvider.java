package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolProvider;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.masterdata.contact.registration.application.dto.RegistrationLinkResponse;
import com.becommerce.crm.masterdata.contact.registration.application.service.RegistrationLinkService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@code enviar_link_cadastro}: gera o link público para o próprio paciente
 * preencher/corrigir seus dados cadastrais, sem pedir CPF pela conversa.
 * O contato vem sempre da sessão, nunca dos argumentos do modelo.
 */
@Component
public class RegistrationLinkToolProvider implements AgentToolProvider {

    private static final Logger log = LoggerFactory.getLogger(RegistrationLinkToolProvider.class);

    static final String SEND_LINK = "enviar_link_cadastro";

    private static final String FAILURE =
            "Não foi possível gerar o link agora. Diga que a equipe vai retornar em breve.";

    /** O modelo escreve este marcador; o link real entra na hora do envio (o modelo erra ao copiar o token). */
    static final String PLACEHOLDER = "{{LINK_CADASTRO}}";
    private static final Pattern ANY_REGISTRATION_URL = Pattern.compile("https?://\\S*?/cadastro/[A-Za-z0-9_\\-]+");
    private static final Duration PENDING_TTL = Duration.ofMinutes(10);

    private final RegistrationLinkService registrationLinkService;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();
    /**
     * Gerar um link novo invalida o anterior: dentro deste prazo o mesmo link é reenviado, senão o que a pessoa
     * já recebeu para de funcionar quando o modelo chama a ferramenta de novo.
     */
    static final Duration REUSE_WINDOW = Duration.ofHours(2);
    private final Map<UUID, Pending> issued = new ConcurrentHashMap<>();

    private record Pending(String url, Instant at) {
    }

    public RegistrationLinkToolProvider(RegistrationLinkService registrationLinkService) {
        this.registrationLinkService = registrationLinkService;
    }

    @Override
    public String id() {
        return "registration_link";
    }

    @Override
    public boolean isAvailable(AgentConfig agent, AgentToolSession session) {
        return session.contactId() != null;
    }

    @Override
    public List<AiProvider.ToolDefinition> definitions() {
        Map<String, Object> schema = Map.of("type", "object", "properties", Map.of());
        return List.of(new AiProvider.ToolDefinition(SEND_LINK,
                "Gera o link para o paciente preencher ou corrigir os próprios dados cadastrais.",
                schema));
    }

    @Override
    public Optional<String> guidance(AgentConfig agent, AgentToolSession session) {
        return Optional.of("Use enviar_link_cadastro só quando a pessoa pedir o link ou precisar informar CPF ou "
                + "documentos; não peça CPF pela conversa e não reenvie o link se ela não pediu. Cadastro nunca é "
                + "condição para atender: passe preço, orçamento e horários mesmo sem cadastro. E-mail, nome, "
                + "nascimento e endereço que ela escrever na conversa você mesma grava com atualizar_cadastro.");
    }

    @Override
    public String execute(AgentToolSession session, AiProvider.ToolCall call) {
        try {
            if (session.contactId() == null) {
                return FAILURE;
            }
            String url = reusableUrl(session.contactId());
            if (url == null) {
                url = registrationLinkService.create(session.companyId(), session.contactId(), null).url();
                issued.put(session.contactId(), new Pending(url, Instant.now()));
            }
            RegistrationLinkResponse link = new RegistrationLinkResponse(url, null);
            if (session.conversationId() == null) {
                return "Link de cadastro: " + link.url() + " (válido por 7 dias). Envie ao paciente.";
            }
            purgeOld();
            pending.put(session.conversationId(), new Pending(link.url(), Instant.now()));
            return "Link de cadastro gerado (válido por 7 dias). Na resposta, escreva exatamente " + PLACEHOLDER
                    + " onde o link deve aparecer: o sistema troca pelo endereço. Não escreva o endereço.";
        } catch (RuntimeException e) {
            log.warn("[AGENT][CADASTRO] falha ao gerar link (company={}): {}", session.companyId(), e.getMessage());
            return FAILURE;
        }
    }

    /**
     * Coloca o link gerado nesta conversa na resposta: troca o marcador, ou um link de cadastro que o modelo
     * tenha copiado errado; sem nenhum dos dois, acrescenta o link no fim. Sem link pendente, não muda nada.
     */
    public String applyPendingLink(UUID conversationId, String text) {
        if (conversationId == null || text == null) {
            return text;
        }
        Pending p = pending.remove(conversationId);
        if (p == null || Duration.between(p.at(), Instant.now()).compareTo(PENDING_TTL) > 0) {
            return text;
        }
        String out = text.replace(PLACEHOLDER, p.url());
        out = ANY_REGISTRATION_URL.matcher(out).replaceAll(Matcher.quoteReplacement(p.url()));
        return out.contains(p.url()) ? out : out.stripTrailing() + "\n\nLink de cadastro: " + p.url();
    }

    private String reusableUrl(UUID contactId) {
        Pending p = issued.get(contactId);
        if (p == null || Duration.between(p.at(), Instant.now()).compareTo(REUSE_WINDOW) > 0) {
            return null;
        }
        return p.url();
    }

    private void purgeOld() {
        Instant limit = Instant.now().minus(PENDING_TTL);
        pending.values().removeIf(p -> p.at().isBefore(limit));
        Instant reuseLimit = Instant.now().minus(REUSE_WINDOW);
        issued.values().removeIf(p -> p.at().isBefore(reuseLimit));
    }
}
