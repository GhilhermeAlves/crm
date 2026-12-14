package com.becommerce.crm.communication.omnichannel.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ApprovedTemplate;
import com.becommerce.crm.communication.omnichannel.application.dto.TemplateSyncStatus;
import com.becommerce.crm.communication.omnichannel.application.port.output.ChannelTemplateRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.TemplateCatalog;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider.TemplateMessage;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider.TemplateParameter;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageAuthor;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.communication.omnichannel.domain.TemplateText;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Modelos aprovados pela Meta: lista, atualização e envio. */
@Service
public class ChannelTemplateService {

    private static final Logger log = LoggerFactory.getLogger(ChannelTemplateService.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int VALUE_MAX = 500;
    /** Limite da Meta para o corpo do modelo já preenchido. */
    private static final int BODY_MAX = 1024;

    static final String NO_ACCOUNT = "Informe o ID da conta do WhatsApp (WABA) no cadastro do canal.";

    private final ChannelTemplateRepository templates;
    private final OmnichannelChannelRepository channels;
    private final OmnichannelConversationRepository conversations;
    private final OmnichannelMessagePersister persister;
    private final WhatsAppEventPublisher publisher;
    private final TemplateCatalog catalog;

    public ChannelTemplateService(ChannelTemplateRepository templates, OmnichannelChannelRepository channels,
                                  OmnichannelConversationRepository conversations,
                                  OmnichannelMessagePersister persister, WhatsAppEventPublisher publisher,
                                  TemplateCatalog catalog) {
        this.templates = templates;
        this.channels = channels;
        this.conversations = conversations;
        this.persister = persister;
        this.publisher = publisher;
        this.catalog = catalog;
    }

    /** Modelo com os campos preenchidos e o texto como o cliente vai ver. */
    public record Filled(TemplateMessage message, String text) {
    }

    public List<ApprovedTemplate> approved(UUID companyId, UUID channelId) {
        return inTenant(companyId, () -> {
            requireChannel(companyId, channelId);
            return templates.findApproved(companyId, channelId);
        });
    }

    public TemplateSyncStatus syncStatus(UUID companyId, UUID channelId) {
        return inTenant(companyId, () -> {
            requireChannel(companyId, channelId);
            return templates.syncStatus(companyId, channelId);
        });
    }

    /** Só anota o pedido: quem fala com a Meta é o job. */
    public TemplateSyncStatus requestSync(UUID companyId, UUID channelId) {
        return inTenant(companyId, () -> {
            Channel channel = requireChannel(companyId, channelId);
            if (channel.getProvider() != ChannelProvider.META_CLOUD) {
                throw new OmnichannelValidationException("Só o canal oficial do WhatsApp usa modelos aprovados.");
            }
            if (accountId(channel) == null) {
                throw new OmnichannelValidationException(NO_ACCOUNT);
            }
            templates.requestSync(companyId, channelId, LocalDateTime.now());
            return templates.syncStatus(companyId, channelId);
        });
    }

    /** Executado pelo job. A falha fica registrada e a lista anterior continua valendo. */
    public void sync(UUID companyId, UUID channelId) {
        inTenant(companyId, () -> {
            String error = null;
            try {
                Channel channel = requireChannel(companyId, channelId);
                String account = accountId(channel);
                if (account == null) {
                    error = NO_ACCOUNT;
                } else {
                    templates.replace(companyId, channelId, catalog.list(account, channel.getCredentialRef()),
                            LocalDateTime.now());
                }
            } catch (OmnichannelProviderException e) {
                log.warn("[WHATSAPP][TEMPLATES] company={} channel={}: {}", companyId, channelId, e.getMessage());
                error = "A Meta não devolveu os modelos (" + e.getMessage() + "). Confira o ID da conta e a "
                        + "permissão da credencial.";
            }
            templates.finishSync(companyId, channelId, error, LocalDateTime.now());
            return null;
        });
    }

    /** Confere o modelo e os campos antes de qualquer gravação. */
    public Filled fill(UUID companyId, UUID channelId, UUID templateId, List<String> values) {
        ApprovedTemplate template = inTenant(companyId, () -> templates.findApproved(companyId, channelId)).stream()
                .filter(t -> t.id().equals(templateId)).findFirst()
                .orElseThrow(() -> new OmnichannelNotFoundException(templateId, "Modelo aprovado"));
        List<String> names = template.variables();
        List<String> given = values == null ? List.of() : values;
        if (given.size() != names.size()) {
            throw new OmnichannelValidationException("Preencha todos os campos do modelo.");
        }
        Map<String, String> byName = new HashMap<>();
        List<TemplateParameter> parameters = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            // A Meta recusa quebra de linha e espaços seguidos nos campos.
            String value = given.get(i) == null ? "" : given.get(i).trim().replaceAll("\\s+", " ");
            if (value.isEmpty() || value.length() > VALUE_MAX) {
                throw new OmnichannelValidationException(value.isEmpty() ? "Preencha todos os campos do modelo."
                        : "Cada campo do modelo pode ter até " + VALUE_MAX + " caracteres.");
            }
            byName.put(names.get(i), value);
            parameters.add(new TemplateParameter(TemplateText.isNumber(names.get(i)) ? null : names.get(i), value));
        }
        String text = TemplateText.render(template.body(), byName);
        if (text.length() > BODY_MAX) {
            throw new OmnichannelValidationException("A mensagem passou de " + BODY_MAX
                    + " caracteres. Encurte os campos.");
        }
        return new Filled(new TemplateMessage(template.name(), template.language(), parameters), text);
    }

    /** Grava a mensagem e a coloca na fila. Não depende da janela de 24h. Devolve o id da mensagem. */
    public UUID send(UUID companyId, UUID conversationId, UUID templateId, List<String> values, Actor actor) {
        Conversation conversation = inTenant(companyId, () -> conversations.findById(conversationId)
                .filter(c -> c.getCompanyId().equals(companyId))
                .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Conversa")));
        Filled filled = fill(companyId, conversation.getChannelId(), templateId, values);
        return inTenant(companyId, () -> {
            Channel channel = requireChannel(companyId, conversation.getChannelId());
            Message message = Message.createOutbound(companyId, conversationId, channel.getId(),
                    channel.getExternalId(), conversation.getExternalPhone(), filled.text(), UUID.randomUUID());
            message.markSentBy(MessageAuthor.HUMAN);
            message.markOrigin(MessageOrigin.AGENT, actor.name());
            Message saved = persister.persistPending(message,
                    m -> templates.attach(companyId, m.getId(), filled.message()));
            SendQueue.enqueue(publisher, saved);
            return saved.getId();
        });
    }

    private Channel requireChannel(UUID companyId, UUID channelId) {
        return channels.findById(channelId).filter(c -> c.getCompanyId().equals(companyId))
                .orElseThrow(() -> new OmnichannelNotFoundException(channelId, "Canal"));
    }

    /** {@code wabaId} da configuração do canal; nulo se não foi preenchido. */
    static String accountId(Channel channel) {
        if (channel.getConfig() == null || channel.getConfig().isBlank()) {
            return null;
        }
        try {
            JsonNode id = JSON.readTree(channel.getConfig()).path("wabaId");
            String value = id.asText("").trim();
            return value.matches("\\d{5,30}") ? value : null;
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
