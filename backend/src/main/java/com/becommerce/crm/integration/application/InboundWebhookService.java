package com.becommerce.crm.integration.application;

import com.becommerce.crm.shared.integration.IntegrationEvents;
import com.becommerce.crm.shared.integration.IntegrationEvent;
import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository;
import com.becommerce.crm.communication.omnichannel.application.service.ConversationFlowService;
import com.becommerce.crm.communication.omnichannel.domain.IgnoredContact;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.integration.application.IntegrationDtos.FieldMapping;
import com.becommerce.crm.integration.application.IntegrationDtos.InboundWebhookRequest;
import com.becommerce.crm.integration.application.IntegrationDtos.InboundWebhookResponse;
import com.becommerce.crm.integration.infrastructure.IntegrationRepository;
import com.becommerce.crm.integration.infrastructure.IntegrationRepository.InboundRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * "Receber dados": links públicos que recebem JSON de outros sistemas. O primeiro
 * envio vira amostra para montar o mapeamento; com fluxo escolhido, cada envio
 * dispara o fluxo na conversa do telefone mapeado.
 */
@Service
public class InboundWebhookService {

    /** Resultado do recebimento (o corpo nunca volta para o remetente). */
    public enum Outcome { ACCEPTED, PAUSED, NOT_FOUND }

    static final int MAX_WEBHOOKS = 50;
    static final int MAX_SAMPLE_CHARS = 64 * 1024;
    private static final Logger log = LoggerFactory.getLogger(InboundWebhookService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final IntegrationRepository repository;
    private final FlowRepository flows;
    private final ConversationFlowService flowService;
    private final ExecutionLogService logs;

    public InboundWebhookService(IntegrationRepository repository, FlowRepository flows,
                                 ConversationFlowService flowService, ExecutionLogService logs) {
        this.repository = repository;
        this.flows = flows;
        this.flowService = flowService;
        this.logs = logs;
    }

    // ---- Cadastro ----

    @Transactional(readOnly = true)
    public List<InboundWebhookResponse> list(UUID companyId) {
        return IntegrationTenant.in(companyId, () -> repository.listInbound(companyId).stream()
                .map(row -> toResponse(row, null)).toList());
    }

    @Transactional(readOnly = true)
    public InboundWebhookResponse get(UUID companyId, UUID id) {
        return IntegrationTenant.in(companyId, () -> toResponse(require(companyId, id), null));
    }

    /** Cria o link; o token completo só aparece nesta resposta. */
    @Transactional
    public InboundWebhookResponse create(UUID companyId, UUID userId, InboundWebhookRequest request) {
        return IntegrationTenant.in(companyId, () -> {
            if (repository.listInbound(companyId).size() >= MAX_WEBHOOKS) {
                throw new OmnichannelValidationException("Limite de " + MAX_WEBHOOKS + " links atingido.");
            }
            validateFlow(companyId, request.flowId());
            String token = newToken();
            UUID id = UUID.randomUUID();
            repository.insertInbound(companyId, id, request.name().strip(), sha256(token), token.substring(0, 8),
                    request.status() == null ? "ACTIVE" : request.status(), mappingJson(request.fieldMapping()),
                    request.flowId(), userId);
            return toResponse(require(companyId, id), token);
        });
    }

    @Transactional
    public InboundWebhookResponse update(UUID companyId, UUID id, InboundWebhookRequest request) {
        return IntegrationTenant.in(companyId, () -> {
            require(companyId, id);
            validateFlow(companyId, request.flowId());
            repository.updateInbound(companyId, id, request.name().strip(),
                    request.status() == null ? "ACTIVE" : request.status(), mappingJson(request.fieldMapping()),
                    request.flowId());
            return toResponse(require(companyId, id), null);
        });
    }

    /** Gera um link novo (o antigo para de funcionar na hora). */
    @Transactional
    public InboundWebhookResponse rotate(UUID companyId, UUID id) {
        return IntegrationTenant.in(companyId, () -> {
            require(companyId, id);
            String token = newToken();
            repository.rotateInboundToken(companyId, id, sha256(token), token.substring(0, 8));
            return toResponse(require(companyId, id), token);
        });
    }

    @Transactional
    public void delete(UUID companyId, UUID id) {
        IntegrationTenant.in(companyId, () -> {
            if (!repository.deleteInbound(companyId, id)) {
                throw new OmnichannelNotFoundException(id, "Link");
            }
            return null;
        });
    }

    // ---- Recebimento público ----

    /**
     * Chamado sem sessão. Nunca revela se o link existe além do status HTTP. Sem
     * transação própria: a amostra fica gravada mesmo se o fluxo não puder começar.
     */
    public Outcome receive(String token, Object payload, String rawPayload) {
        if (token == null || !token.matches("[0-9a-f]{64}")) {
            return Outcome.NOT_FOUND;
        }
        Optional<UUID> company = repository.resolveInboundCompany(token);
        if (company.isEmpty()) {
            return Outcome.NOT_FOUND;
        }
        UUID companyId = company.get();
        InboundRow row = IntegrationTenant.in(companyId, () -> repository.findInboundByHash(companyId, sha256(token)))
                .orElse(null);
        if (row == null) {
            return Outcome.NOT_FOUND;
        }
        if ("PAUSED".equals(row.status())) {
            logs.record(companyId, ExecutionLogService.INBOUND_PARTNER, row.id(), row.name(), "link " + row.tokenPrefix(),
                    202, false, null, "Link pausado: envio ignorado.", payload);
            return Outcome.PAUSED;
        }
        String sample = rawPayload != null && rawPayload.length() <= MAX_SAMPLE_CHARS
                ? repository.writeJson(payload) : repository.writeJson(Map.of("aviso", "Corpo grande demais para amostra."));
        IntegrationTenant.in(companyId, () -> {
            repository.saveSample(companyId, row.id(), sample);
            return null;
        });

        String result = dispatchFlow(companyId, row, payload);
        logs.record(companyId, ExecutionLogService.INBOUND_PARTNER, row.id(), row.name(), "link " + row.tokenPrefix(),
                200, result == null, null, result, payload);
        IntegrationEvents.emit(companyId, "integration.data_received",
                IntegrationEvents.data("linkId", row.id(), "linkName",
                        row.name()), IntegrationEvent.Scope.NONE);
        return Outcome.ACCEPTED;
    }

    /** @return {@code null} se correu bem (ou não há fluxo); senão, o motivo. */
    private String dispatchFlow(UUID companyId, InboundRow row, Object payload) {
        if (row.flowId() == null) {
            return null;
        }
        FieldMapping mapping = readMapping(row.fieldMapping());
        Object phoneValue = mapping.phone() == null ? null : JsonPaths.read(payload, mapping.phone());
        String phone = phoneValue == null ? null : String.valueOf(phoneValue).replaceAll("\\D", "");
        if (phone == null || phone.length() < 10) {
            return "Telefone não encontrado no corpo (mapeamento \"" + mapping.phone() + "\").";
        }
        List<String> variants = IgnoredContact.phoneVariants(phone);
        Optional<UUID> conversation = IntegrationTenant.in(companyId,
                () -> repository.latestConversationByPhone(companyId, variants));
        if (conversation.isEmpty()) {
            return "Nenhuma conversa com o telefone recebido.";
        }
        Map<String, Object> variables = new LinkedHashMap<>();
        if (mapping.variables() != null) {
            mapping.variables().forEach((name, path) -> variables.put(name, JsonPaths.read(payload, path)));
        }
        if (mapping.name() != null) {
            variables.put("nome", JsonPaths.read(payload, mapping.name()));
        }
        variables.put("telefone", phone);
        try {
            flowService.startWithVariables(companyId, conversation.get(), row.flowId(),
                    new Actor(null, "Integração " + row.name()), variables);
            return null;
        } catch (RuntimeException e) {
            log.info("[INTEGRACOES] link {} não iniciou o fluxo: {}", row.tokenPrefix(), e.getMessage());
            return e.getMessage();
        } finally {
            // O serviço de fluxos limpa o contexto da empresa ao terminar.
            com.becommerce.crm.shared.tenant.context.TenantContext.clearCompanyId();
        }
    }

    // ---- util ----

    private void validateFlow(UUID companyId, UUID flowId) {
        if (flowId != null && flows.find(companyId, flowId).isEmpty()) {
            throw new OmnichannelNotFoundException(flowId, "Fluxo");
        }
    }

    private InboundRow require(UUID companyId, UUID id) {
        return repository.findInbound(companyId, id).orElseThrow(() -> new OmnichannelNotFoundException(id, "Link"));
    }

    private String mappingJson(FieldMapping mapping) {
        FieldMapping m = mapping == null ? FieldMapping.empty() : mapping;
        if (m.variables() != null) {
            if (m.variables().size() > 30) {
                throw new OmnichannelValidationException("Use até 30 variáveis.");
            }
            m.variables().keySet().forEach(k -> {
                if (k == null || !k.matches("[A-Za-z][A-Za-z0-9_]{0,39}")) {
                    throw new OmnichannelValidationException("Nome de variável inválido: " + k);
                }
            });
        }
        return repository.writeJson(m);
    }

    private FieldMapping readMapping(String raw) {
        Map<String, Object> m = repository.readMap(raw);
        Map<String, String> vars = new LinkedHashMap<>();
        if (m.get("variables") instanceof Map<?, ?> v) {
            v.forEach((k, val) -> vars.put(String.valueOf(k), String.valueOf(val)));
        }
        return new FieldMapping((String) m.get("phone"), (String) m.get("name"), vars);
    }

    private InboundWebhookResponse toResponse(InboundRow row, String token) {
        return new InboundWebhookResponse(row.id(), row.name(), row.status(), row.tokenPrefix(),
                repository.readJson(row.samplePayload()), row.sampleReceivedAt(), readMapping(row.fieldMapping()),
                row.flowId(), row.createdAt(), token);
    }

    static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    static String sha256(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
