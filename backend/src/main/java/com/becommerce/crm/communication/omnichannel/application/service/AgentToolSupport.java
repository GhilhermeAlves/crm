package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.shared.tenant.context.TenantContext;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Peças comuns das ferramentas do agente que agem no CRM (funil, catálogo): argumentos, tenant e contato. */
final class AgentToolSupport {

    static final String TYPE = "type";
    static final String DESCRIPTION = "description";
    private static final BigDecimal MIN_AMOUNT = new BigDecimal("0.01");

    private AgentToolSupport() {
    }

    /** Propriedade do schema JSON de uma ferramenta. */
    static Map<String, Object> prop(String type, String description) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put(TYPE, type);
        p.put(DESCRIPTION, description);
        return p;
    }

    static Map<String, Object> schema(Map<String, Object> props, List<String> required) {
        return Map.of(TYPE, "object", "properties", props, "required", required);
    }

    static String text(Object value) {
        if (value == null) {
            return null;
        }
        String s = String.valueOf(value).trim();
        return s.isEmpty() ? null : s;
    }

    static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    /** Valor vindo do modelo (número ou texto como "1.500,00"); nulo quando ausente, inválido ou zero. */
    static BigDecimal money(Object value) {
        if (value == null) {
            return null;
        }
        try {
            BigDecimal amount = value instanceof Number n
                    ? new BigDecimal(n.toString()) : parseText(String.valueOf(value));
            return amount.compareTo(MIN_AMOUNT) < 0 ? null : amount.setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal parseText(String raw) {
        String s = raw.replace("R$", "").replace(" ", "").trim();
        if (s.contains(",")) {
            s = s.replace(".", "").replace(",", ".");
        } else if (isThousands(s)) {
            s = s.replace(".", ""); // "1.500": ponto de milhar, sem centavos
        }
        return new BigDecimal(s);
    }

    /** "1.500" ou "12.500.000": grupos de três dígitos depois de cada ponto. */
    static boolean isThousands(String s) {
        String[] groups = s.split("\\.", -1);
        if (groups.length < 2 || groups[0].isEmpty() || groups[0].length() > 3 || !digits(groups[0])) {
            return false;
        }
        for (int i = 1; i < groups.length; i++) {
            if (groups[i].length() != 3 || !digits(groups[i])) {
                return false;
            }
        }
        return true;
    }

    private static boolean digits(String s) {
        return s.chars().allMatch(Character::isDigit);
    }

    /** Roda com a empresa da sessão e devolve o tenant que estava antes (os serviços limpam o contexto). */
    static <T> T inTenant(UUID companyId, Supplier<T> work) {
        UUID previous = TenantContext.hasCompanyId() ? TenantContext.getCompanyId() : null;
        try {
            TenantContext.setCompanyId(companyId);
            return work.get();
        } finally {
            if (previous != null) {
                TenantContext.setCompanyId(previous);
            } else {
                TenantContext.clear();
            }
        }
    }

    static ChannelType channelType(OmnichannelChannelRepository channels, Conversation conversation) {
        return channels.findById(conversation.getChannelId()).map(Channel::getType).orElse(ChannelType.WHATSAPP);
    }

    /**
     * Contato da conversa. Sem contato vinculado, procura pelo canal; com {@code name}, cadastra a pessoa
     * quando ainda não existe. Vincula o contato achado à conversa. Nulo quando não há e não cria.
     */
    static UUID contactOf(AgentToolSession session, Conversation conversation, ChannelType type, String name,
                          ConversationContactResolver contacts, OmnichannelConversationRepository conversations) {
        if (conversation.getContactId() != null) {
            return conversation.getContactId();
        }
        UUID companyId = session.companyId();
        UUID found = inTenant(companyId, () -> contacts.find(companyId, conversation, type));
        if (found == null && name != null) {
            String phone = type == ChannelType.WHATSAPP ? conversation.getExternalPhone() : null;
            found = inTenant(companyId, () -> contacts.create(companyId, name, phone, type));
        }
        if (found == null) {
            return null;
        }
        conversation.assignContact(found);
        inTenant(companyId, () -> conversations.save(conversation));
        return found;
    }
}
