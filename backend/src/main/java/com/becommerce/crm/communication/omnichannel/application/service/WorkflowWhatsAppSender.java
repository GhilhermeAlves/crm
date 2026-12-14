package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.IgnoredContact;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageAuthor;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.masterdata.contact.domain.Contact;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ação "Enviar WhatsApp" do workflow: troca as variáveis {{contato.*}}, usa o canal de WhatsApp
 * ativo da empresa, reaproveita a conversa do número (ou abre uma, sem dono) e põe a mensagem na
 * fila de envio (WhatsAppSendEvent). Sem telefone ou sem canal, não envia e só registra aviso.
 */
@Service
public class WorkflowWhatsAppSender {

    private static final Logger log = LoggerFactory.getLogger(WorkflowWhatsAppSender.class);
    private static final Pattern VAR = Pattern.compile("\\{\\{\\s*contato\\.([a-zA-Z]+)\\s*}}");

    private final ContactRepository contacts;
    private final OmnichannelChannelRepository channels;
    private final OmnichannelConversationRepository conversations;
    private final OmnichannelMessagePersister persister;
    private final WhatsAppEventPublisher publisher;

    public WorkflowWhatsAppSender(ContactRepository contacts, OmnichannelChannelRepository channels,
                                  OmnichannelConversationRepository conversations,
                                  OmnichannelMessagePersister persister, WhatsAppEventPublisher publisher) {
        this.contacts = contacts;
        this.channels = channels;
        this.conversations = conversations;
        this.persister = persister;
        this.publisher = publisher;
    }

    /** Devolve o resultado em texto para o histórico do workflow. Nunca lança por falta de dado. */
    public String send(UUID companyId, UUID contactId, String template, String workflowName) {
        TenantContext.setCompanyId(companyId);
        if (template == null || template.isBlank()) {
            log.warn("Workflow '{}': mensagem de WhatsApp vazia (company={})", workflowName, companyId);
            return "Não enviado: mensagem vazia.";
        }
        Optional<Contact> contact = contactId == null ? Optional.empty() : contacts.findById(contactId);
        String phone = contact.map(c -> firstNonBlank(c.getMobile(), c.getPhone())).orElse(null);
        if (phone == null) {
            log.warn("Workflow '{}': contato sem telefone, WhatsApp não enviado (company={}, contact={})",
                    workflowName, companyId, contactId);
            return "Não enviado: contato sem telefone.";
        }
        Optional<Channel> channel = channels.findByCompanyId(companyId).stream()
                .filter(c -> c.getType() == ChannelType.WHATSAPP && c.getStatus() == ChannelStatus.ACTIVE)
                .min(Comparator.comparing(c -> String.valueOf(c.getId())));
        if (channel.isEmpty()) {
            log.warn("Workflow '{}': empresa sem canal de WhatsApp ativo (company={})", workflowName, companyId);
            return "Não enviado: nenhum canal de WhatsApp ativo.";
        }
        Channel ch = channel.get();
        String normalized = IgnoredContact.normalizePhone(phone);
        Conversation conversation = IgnoredContact.phoneVariants(normalized).stream()
                .map(p -> conversations.findByCompanyAndChannelAndPhone(companyId, ch.getId(), p))
                .flatMap(Optional::stream).findFirst()
                .orElseGet(() -> conversations.save(Conversation.create(companyId, ch.getId(), contactId, normalized)));
        String body = interpolate(template, contact.get());
        Message message = Message.createOutbound(companyId, conversation.getId(), ch.getId(), ch.getExternalId(),
                conversation.getExternalPhone(), body, UUID.randomUUID());
        message.markSentBy(MessageAuthor.HUMAN);
        message.markOrigin(MessageOrigin.SYSTEM, "Workflow: " + workflowName);
        Message persisted = persister.persistPending(message);
        TenantContext.setCompanyId(companyId);
        SendQueue.enqueue(publisher, persisted);
        return "WhatsApp enfileirado: " + persisted.getId();
    }

    static String interpolate(String template, Contact c) {
        String first = c.getFirstName() == null ? "" : c.getFirstName().strip();
        String full = (first + " " + (c.getLastName() == null ? "" : c.getLastName().strip())).strip();
        Map<String, String> values = Map.of(
                "nome", full,
                "primeironome", first.contains(" ") ? first.substring(0, first.indexOf(' ')) : first,
                "telefone", firstNonBlank(c.getMobile(), c.getPhone()) == null ? ""
                        : firstNonBlank(c.getMobile(), c.getPhone()));
        Matcher m = VAR.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String v = values.getOrDefault(m.group(1).toLowerCase(java.util.Locale.ROOT), "");
            m.appendReplacement(sb, Matcher.quoteReplacement(v));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a;
        }
        return b != null && !b.isBlank() ? b : null;
    }
}
