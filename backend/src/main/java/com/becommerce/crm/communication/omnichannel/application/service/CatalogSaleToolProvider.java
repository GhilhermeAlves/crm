package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolProvider;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.masterdata.catalog.application.dto.CatalogItemResponse;
import com.becommerce.crm.masterdata.catalog.application.service.CatalogService;
import com.becommerce.crm.masterdata.catalog.domain.CatalogItemType;
import com.becommerce.crm.masterdata.company.application.service.CompanyModulesService;
import com.becommerce.crm.masterdata.company.domain.CompanyModule;
import com.becommerce.crm.sales.order.application.OrderRequest;
import com.becommerce.crm.sales.order.application.OrderService;
import com.becommerce.crm.sales.order.application.OrderView;
import com.becommerce.crm.sales.order.domain.OrderValidationException;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.dto.UpdateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.inTenant;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.prop;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.schema;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.text;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.truncate;

/**
 * Venda pelo catálogo na conversa: {@code consultar_catalogo} devolve produtos e serviços ativos com preço e
 * estoque (com o módulo Estoque), e {@code registrar_pedido} lança o pedido (tela Pedidos) com os itens
 * escolhidos. Preço vem sempre do catálogo, nunca do modelo; empresa e contato vêm da sessão. Exige os módulos
 * Catálogo e Vendas.
 */
@Component
public class CatalogSaleToolProvider implements AgentToolProvider {

    private static final Logger log = LoggerFactory.getLogger(CatalogSaleToolProvider.class);

    static final String SEARCH = "consultar_catalogo";
    static final String ORDER = "registrar_pedido";
    static final int SEARCH_LIMIT = 10;
    static final int DESCRIPTION_LIMIT = 200;
    static final int MAX_ITEMS = 30;

    private static final String STRING = "string";
    private static final String NOT_REGISTERED = "Pedido não registrado: ";
    private static final String SEARCH_FAILURE =
            "Não foi possível consultar o catálogo agora. Diga que vai confirmar com a equipe.";
    private static final String FAILURE = "Não foi possível registrar o pedido agora. Diga que a equipe vai "
            + "confirmar o pedido em instantes.";

    private final OmnichannelConversationRepository conversationRepository;
    private final OmnichannelChannelRepository channelRepository;
    private final ConversationContactResolver contacts;
    private final CatalogService catalog;
    private final OrderService orders;
    private final CompanyModulesService modules;

    public CatalogSaleToolProvider(OmnichannelConversationRepository conversationRepository,
                                   OmnichannelChannelRepository channelRepository,
                                   ConversationContactResolver contacts,
                                   CatalogService catalog,
                                   OrderService orders,
                                   CompanyModulesService modules) {
        this.conversationRepository = conversationRepository;
        this.channelRepository = channelRepository;
        this.contacts = contacts;
        this.catalog = catalog;
        this.orders = orders;
        this.modules = modules;
    }

    /** Itens aceitos e o que impediu os outros. */
    record CheckedItems(List<OrderRequest.Item> items, List<String> problems) {
    }

    @Override
    public String id() {
        return "catalog_sale";
    }

    /** Buscar no catálogo só lê: roda também no "Testar" do agente. */
    @Override
    public boolean readOnly(String toolName) {
        return SEARCH.equals(toolName);
    }

    @Override
    public boolean isAvailable(AgentConfig agent, AgentToolSession session) {
        return session.conversationId() != null
                && modules.isEnabled(session.companyId(), CompanyModule.CATALOG)
                && modules.isEnabled(session.companyId(), CompanyModule.SALES);
    }

    @Override
    public List<AiProvider.ToolDefinition> definitions() {
        Map<String, Object> searchProps = Map.of("busca",
                prop(STRING, "Nome, categoria ou código do produto; vazio lista os primeiros itens"));
        Map<String, Object> itemProps = new LinkedHashMap<>();
        itemProps.put("id", prop(STRING, "id do item, vindo de consultar_catalogo"));
        itemProps.put("quantidade", prop("number", "Quantidade"));
        Map<String, Object> items = prop("array", "Itens do pedido");
        items.put("items", schema(itemProps, List.of("id", "quantidade")));
        Map<String, Object> fulfillment = prop(STRING, "entrega no endereço ou retirada no local");
        fulfillment.put("enum", List.of("entrega", "retirada"));
        Map<String, Object> orderProps = new LinkedHashMap<>();
        orderProps.put("nome", prop(STRING, "Nome de quem está comprando"));
        orderProps.put("itens", items);
        orderProps.put("entrega", fulfillment);
        orderProps.put("endereco", prop(STRING, "Endereço completo, se for entrega"));
        orderProps.put("taxa_entrega", prop("number", "Taxa de entrega informada à pessoa, se houver"));
        orderProps.put("pagamento", prop(STRING, "Forma de pagamento combinada"));
        orderProps.put("observacoes", prop(STRING, "Tamanho, cor, recado e outros detalhes"));
        return List.of(
                new AiProvider.ToolDefinition(SEARCH,
                        "Consulta produtos e serviços do catálogo com preço e estoque.",
                        schema(searchProps, List.of())),
                new AiProvider.ToolDefinition(ORDER,
                        "Registra o pedido da pessoa desta conversa com os itens escolhidos do catálogo.",
                        schema(orderProps, List.of("nome", "itens", "entrega"))));
    }

    @Override
    public Optional<String> guidance(AgentConfig agent, AgentToolSession session) {
        return Optional.of("Para falar de produto, preço ou estoque, use consultar_catalogo: nunca invente preço "
                + "nem disponibilidade. Quando a pessoa confirmar os itens, a quantidade e se é entrega (com "
                + "endereço) ou retirada, use registrar_pedido uma vez e repita para ela o resumo com o total. "
                + "Para calcular valores: o preço vale por unidade do item (kit, peça, hora), conforme o nome, a "
                + "unidade e a descrição; multiplique pela quantidade que a pessoa pediu. Adicional cobrado \"por "
                + "peça\" multiplica pelo número de peças. Siga as regras de cobrança da descrição e da base de "
                + "conhecimento (ex.: quando um serviço não é cobrado). Mostre a conta item a item. Ao repetir um total, "
                + "refaça a conta com consultar_catalogo: não copie valores de mensagens anteriores, que podem "
                + "estar errados. Só diga que o pedido foi registrado depois que registrar_pedido confirmar; "
                + "orçamento passado não é pedido registrado. Peça personalizada se monta com os itens do "
                + "catálogo que a cobram (ex.: modelagem uma vez por modelo novo mais o produto impresso); "
                + "descreva a peça em observacoes. Se nenhum item do catálogo cobre o que a pessoa fechou, nunca "
                + "diga que não dá para seguir: registre o valor combinado no negócio (atualizar_oportunidade), "
                + "avance o funil e passe para a equipe confirmar o pedido.");
    }

    @Override
    public String execute(AgentToolSession session, AiProvider.ToolCall call) {
        Map<String, Object> args = call.arguments() == null ? Map.of() : call.arguments();
        boolean isOrder = ORDER.equals(call.name());
        try {
            return isOrder ? order(session, args) : search(session, args);
        } catch (OrderValidationException e) {
            return NOT_REGISTERED + e.getMessage();
        } catch (RuntimeException e) {
            log.warn("[AGENT][CATALOG] falha em {} (company={}, conversation={}): {}", call.name(),
                    session.companyId(), session.conversationId(), e.getMessage());
            return isOrder ? FAILURE : SEARCH_FAILURE;
        }
    }

    private String search(AgentToolSession session, Map<String, Object> args) {
        String query = text(args.get("busca"));
        List<CatalogItemResponse> found = inTenant(session.companyId(),
                () -> catalog.list(session.companyId(), query, null, true, 0, SEARCH_LIMIT)).content();
        boolean stock = tracksStock(session.companyId());
        if (found.isEmpty() && query != null) {
            // A pessoa descreve o que quer ("lembrancinha de dinossauro"), não o nome do item: sem
            // resultado, o agente vê o catálogo e decide se algum item (inclusive personalizado) serve.
            List<CatalogItemResponse> all = inTenant(session.companyId(),
                    () -> catalog.list(session.companyId(), null, null, true, 0, SEARCH_LIMIT)).content();
            if (all.isEmpty()) {
                return "O catálogo está vazio.";
            }
            return "Nada com \"" + query + "\" no nome. Itens do catálogo; veja pela descrição se algum atende"
                    + " ao pedido (itens personalizados aceitam o tema da pessoa):\n"
                    + all.stream().map(i -> line(i, stock)).collect(Collectors.joining("\n"));
        }
        if (found.isEmpty()) {
            return "O catálogo está vazio.";
        }
        return found.stream().map(i -> line(i, stock)).collect(Collectors.joining("\n"));
    }

    /** O saldo só vale com o módulo Estoque ligado; sem ele, os produtos ficam com saldo zero. */
    private boolean tracksStock(UUID companyId) {
        return modules.isEnabled(companyId, CompanyModule.INVENTORY);
    }

    static String line(CatalogItemResponse i, boolean stock) {
        StringBuilder sb = new StringBuilder("id=").append(i.id()).append(" | ").append(i.name())
                .append(" | ").append(brl(i.price()));
        String unit = unitLabel(i.unit());
        if (unit != null) {
            sb.append(" por ").append(unit);
        }
        if (i.madeToOrder()) {
            sb.append(" | sob encomenda (vende sem estoque)");
        } else if (stock && i.type() == CatalogItemType.PRODUCT) {
            sb.append(" | estoque: ").append(Math.max(i.quantity(), 0));
        }
        if (i.category() != null) {
            sb.append(" | ").append(i.category());
        }
        // A descrição deixa o agente explicar o item (ex.: os módulos MODULO-* da vitrine do convite).
        if (i.description() != null && !i.description().isBlank()) {
            String text = i.description().strip().replaceAll("\\s+", " ");
            sb.append(" | ").append(text.length() > DESCRIPTION_LIMIT
                    ? text.substring(0, DESCRIPTION_LIMIT) + "…" : text);
        }
        return sb.toString();
    }

    private String order(AgentToolSession session, Map<String, Object> args) {
        String name = Optional.ofNullable(text(args.get("nome"))).orElse(text(session.senderName()));
        if (name == null) {
            return "Falta o nome de quem está comprando.";
        }
        CheckedItems checked = checkItems(session.companyId(), args.get("itens"));
        if (!checked.problems().isEmpty()) {
            return NOT_REGISTERED + String.join("; ", checked.problems())
                    + ". Use consultar_catalogo e confirme com a pessoa. Se o que ela fechou não está no "
                    + "catálogo, não recuse: registre o valor no negócio e passe para a equipe confirmar.";
        }
        if (checked.items().isEmpty() || checked.items().size() > MAX_ITEMS) {
            return NOT_REGISTERED + "informe de 1 a " + MAX_ITEMS + " itens.";
        }
        Conversation conversation = conversationRepository.findById(session.conversationId()).orElse(null);
        if (conversation == null) {
            return FAILURE;
        }
        ChannelType type = AgentToolSupport.channelType(channelRepository, conversation);
        String phone = type == ChannelType.WHATSAPP ? conversation.getExternalPhone() : null;
        UUID contactId = AgentToolSupport.contactOf(session, conversation, type, name, contacts,
                conversationRepository);
        OrderRequest request = request(args, contactId, name, phone, checked.items());
        OrderView created = inTenant(session.companyId(), () -> orders.create(session.companyId(), request, null));
        log.info("[AGENT][CATALOG] pedido {} registrado (company={}, conversation={})", created.number(),
                session.companyId(), session.conversationId());
        String deal = updateOpenDeal(session.companyId(), contactId, created);
        return "Pedido nº " + created.number() + " registrado. Total " + brl(created.total())
                + (created.deliveryFee() != null && created.deliveryFee().signum() > 0
                        ? " (com entrega de " + brl(created.deliveryFee()) + ")" : "")
                + ". Repita o resumo para a pessoa com este total e diga que a equipe confirma o pagamento e a "
                + "entrega." + deal;
    }

    private OpportunityUseCase opportunities;

    /** Opcional: com ele, o pedido registrado leva o valor para o negócio aberto da pessoa. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setOpportunities(OpportunityUseCase opportunities) {
        this.opportunities = opportunities;
    }

    /** O pedido fecha o valor: o negócio aberto da pessoa passa a ter o total do pedido. */
    private String updateOpenDeal(UUID companyId, UUID contactId, OrderView order) {
        if (opportunities == null || contactId == null || order.total() == null || order.total().signum() <= 0) {
            return "";
        }
        try {
            Optional<OpportunityResponse> open = inTenant(companyId, () -> opportunities.search(companyId,
                    OpportunityStatus.OPEN, null, contactId, null, null, 1)).stream().findFirst();
            if (open.isEmpty()) {
                return "";
            }
            inTenant(companyId, () -> opportunities.update(companyId, open.get().id(),
                    new UpdateOpportunityRequest(null, order.total(), null, null, null), null));
            return " O valor do negócio foi atualizado para o total do pedido; conclua os passos da etapa e use "
                    + "mover_oportunidade para a etapa de fechamento.";
        } catch (RuntimeException e) {
            log.warn("[AGENT][CATALOG] pedido {} sem valor no negócio (company={}): {}", order.number(), companyId,
                    e.getMessage());
            return "";
        }
    }

    static OrderRequest request(Map<String, Object> args, UUID contactId, String name, String phone,
                                List<OrderRequest.Item> items) {
        String fulfillment = "retirada".equalsIgnoreCase(text(args.get("entrega"))) ? "PICKUP" : "DELIVERY";
        String extra = text(args.get("observacoes"));
        String notes = truncate("Pedido pelo agente de IA" + (extra == null ? "." : ": " + extra), 1000);
        BigDecimal fee = "DELIVERY".equals(fulfillment) ? AgentToolSupport.money(args.get("taxa_entrega")) : null;
        return new OrderRequest(contactId, truncate(name, 150), truncate(phone, 30), fulfillment,
                text(args.get("endereco")), truncate(text(args.get("pagamento")), 40), false, fee, notes, items);
    }

    /** Confere cada item no catálogo: existe, está ativo e, com o módulo Estoque, tem saldo. Preço do catálogo. */
    CheckedItems checkItems(UUID companyId, Object rawItems) {
        boolean stock = tracksStock(companyId);
        List<OrderRequest.Item> items = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        List<?> entries = rawItems instanceof List<?> l ? l : List.of();
        for (Object raw : entries) {
            if (raw instanceof Map<?, ?> entry) {
                checkItem(companyId, entry, stock, items, problems);
            }
        }
        return new CheckedItems(items, problems);
    }

    private void checkItem(UUID companyId, Map<?, ?> entry, boolean stock, List<OrderRequest.Item> items,
                           List<String> problems) {
        UUID id = uuid(entry.get("id"));
        BigDecimal quantity = AgentToolSupport.money(entry.get("quantidade"));
        if (id == null || quantity == null) {
            problems.add("item sem id ou quantidade");
            return;
        }
        CatalogItemResponse product = find(companyId, id);
        if (product == null || !product.active()) {
            problems.add("item " + id + " não está no catálogo");
        } else if (stock && product.type() == CatalogItemType.PRODUCT && !product.madeToOrder()
                && BigDecimal.valueOf(product.quantity()).compareTo(quantity) < 0) {
            problems.add(product.name() + " só tem " + Math.max(product.quantity(), 0) + " em estoque");
        } else {
            items.add(new OrderRequest.Item(product.id(), product.name(), quantity,
                    product.price() == null ? BigDecimal.ZERO : product.price()));
        }
    }

    private CatalogItemResponse find(UUID companyId, UUID id) {
        try {
            return inTenant(companyId, () -> catalog.getById(companyId, id));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Unidade de estoque do produto (CAIXA, PACOTE...) em texto para o agente; nulo sem unidade. */
    static String unitLabel(String unit) {
        if (unit == null || unit.isBlank()) {
            return null;
        }
        return switch (unit.strip().toUpperCase(Locale.ROOT)) {
            case "MILILITROS" -> "ml";
            case "UNIDADE" -> "unidade";
            case "CAIXA" -> "caixa";
            case "CARTELA" -> "cartela";
            case "PACOTE" -> "pacote";
            case "ROLO" -> "rolo";
            default -> unit.strip().toLowerCase(Locale.ROOT);
        };
    }

    static String brl(BigDecimal value) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))
                .format(value == null ? BigDecimal.ZERO : value).replace(' ', ' ');
    }

    private static UUID uuid(Object value) {
        try {
            return value == null ? null : UUID.fromString(String.valueOf(value).trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
