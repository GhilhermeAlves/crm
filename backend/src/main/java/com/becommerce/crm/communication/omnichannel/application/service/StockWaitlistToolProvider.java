package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolProvider;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.StockWaitlistRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.masterdata.catalog.application.dto.CatalogItemResponse;
import com.becommerce.crm.masterdata.catalog.application.service.CatalogService;
import com.becommerce.crm.masterdata.catalog.domain.CatalogItemType;
import com.becommerce.crm.masterdata.company.application.service.CompanyModulesService;
import com.becommerce.crm.masterdata.company.domain.CompanyModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.inTenant;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.prop;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.schema;

/**
 * {@code avisar_quando_chegar}: a pessoa quer um produto sem saldo suficiente; o agente guarda o pedido
 * e, quando o estoque sobe ({@link StockWaitlistNotifier}), ela recebe um WhatsApp avisando.
 */
@Component
public class StockWaitlistToolProvider implements AgentToolProvider {

    private static final Logger log = LoggerFactory.getLogger(StockWaitlistToolProvider.class);

    static final String NOTIFY = "avisar_quando_chegar";

    private final StockWaitlistRepository waitlist;
    private final OmnichannelConversationRepository conversations;
    private final CatalogService catalog;
    private final CompanyModulesService modules;

    public StockWaitlistToolProvider(StockWaitlistRepository waitlist,
                                     OmnichannelConversationRepository conversations,
                                     CatalogService catalog,
                                     CompanyModulesService modules) {
        this.waitlist = waitlist;
        this.conversations = conversations;
        this.catalog = catalog;
        this.modules = modules;
    }

    @Override
    public String id() {
        return "stock_waitlist";
    }

    @Override
    public boolean isAvailable(AgentConfig agent, AgentToolSession session) {
        return session.conversationId() != null
                && modules.isEnabled(session.companyId(), CompanyModule.CATALOG)
                && modules.isEnabled(session.companyId(), CompanyModule.INVENTORY);
    }

    @Override
    public List<AiProvider.ToolDefinition> definitions() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("id", prop("string", "id do produto, como veio de consultar_catalogo"));
        props.put("quantidade", prop("number", "Quantidade que a pessoa quer"));
        return List.of(new AiProvider.ToolDefinition(NOTIFY,
                "Guarda o pedido de aviso: quando o produto voltar ao estoque, a pessoa recebe uma mensagem.",
                schema(props, List.of("id"))));
    }

    @Override
    public Optional<String> guidance(AgentConfig agent, AgentToolSession session) {
        return Optional.of("Produto sem estoque (ou com menos do que a pessoa quer) não é motivo para encerrar: "
                + "ofereça avisar quando chegar e, se ela aceitar, use avisar_quando_chegar. Produto sob "
                + "encomenda vende normalmente, sem olhar estoque.");
    }

    @Override
    public String execute(AgentToolSession session, AiProvider.ToolCall call) {
        Map<String, Object> args = call.arguments() == null ? Map.of() : call.arguments();
        UUID itemId = uuid(args.get("id"));
        if (itemId == null) {
            return "Informe o id do produto (use consultar_catalogo).";
        }
        try {
            CatalogItemResponse item = inTenant(session.companyId(),
                    () -> catalog.getById(session.companyId(), itemId));
            if (item == null || !item.active() || item.type() != CatalogItemType.PRODUCT) {
                return "Esse item não é um produto do catálogo.";
            }
            if (item.madeToOrder()) {
                return item.name() + " é sob encomenda: não depende de estoque, pode seguir com o pedido.";
            }
            Integer quantity = quantity(args.get("quantidade"));
            if (quantity != null && item.quantity() >= quantity) {
                return item.name() + " já tem " + item.quantity() + " em estoque: pode seguir com o pedido.";
            }
            Conversation conversation = conversations.findById(session.conversationId()).orElse(null);
            UUID contactId = conversation == null ? session.contactId() : conversation.getContactId();
            inTenant(session.companyId(), () -> {
                waitlist.add(session.companyId(), itemId, session.conversationId(), contactId, quantity);
                return null;
            });
            log.info("[AGENT][STOCK] aviso de estoque guardado item={} (company={}, conversation={})", itemId,
                    session.companyId(), session.conversationId());
            return "Combinado: quando " + item.name() + " voltar ao estoque, a pessoa recebe uma mensagem. "
                    + "Diga isso a ela.";
        } catch (RuntimeException e) {
            log.warn("[AGENT][STOCK] falha ao guardar aviso (company={}, conversation={}): {}",
                    session.companyId(), session.conversationId(), e.getMessage());
            return "Não deu para guardar o aviso agora. Diga que a equipe avisa quando o produto chegar.";
        }
    }

    static Integer quantity(Object raw) {
        BigDecimal value = AgentToolSupport.money(raw);
        if (value == null || value.signum() <= 0) {
            return null;
        }
        return value.setScale(0, java.math.RoundingMode.CEILING).intValueExact();
    }

    private static UUID uuid(Object value) {
        try {
            return value == null ? null : UUID.fromString(String.valueOf(value).trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
