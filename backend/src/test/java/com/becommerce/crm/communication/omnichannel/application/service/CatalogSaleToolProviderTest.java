package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.masterdata.catalog.application.dto.CatalogItemResponse;
import com.becommerce.crm.masterdata.catalog.application.service.CatalogService;
import com.becommerce.crm.masterdata.catalog.domain.CatalogItemType;
import com.becommerce.crm.masterdata.company.application.service.CompanyModulesService;
import com.becommerce.crm.masterdata.company.domain.CompanyModule;
import com.becommerce.crm.masterdata.contact.application.port.in.ContactUseCase;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.sales.order.application.OrderRequest;
import com.becommerce.crm.sales.order.application.OrderService;
import com.becommerce.crm.sales.order.application.OrderView;
import com.becommerce.crm.shared.application.dto.PageResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogSaleToolProviderTest {

    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final OmnichannelChannelRepository channels = mock(OmnichannelChannelRepository.class);
    private final CatalogService catalog = mock(CatalogService.class);
    private final OrderService orders = mock(OrderService.class);
    private final CompanyModulesService modules = mock(CompanyModulesService.class);
    private final CatalogSaleToolProvider provider = new CatalogSaleToolProvider(conversations, channels,
            new ConversationContactResolver(mock(ContactRepository.class), mock(ContactUseCase.class)),
            catalog, orders, modules);

    private final UUID companyId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();
    private final CatalogItemResponse camiseta = item("Camiseta preta M", CatalogItemType.PRODUCT, "89.90", 3);
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        Channel channel = Channel.create(companyId, ChannelType.WHATSAPP, ChannelProvider.EVOLUTION, "Canal", "ext",
                null, null);
        conversation = Conversation.create(companyId, channel.getId(), contactId, "5534999998888");
        when(conversations.findById(conversation.getId())).thenReturn(Optional.of(conversation));
        when(channels.findById(channel.getId())).thenReturn(Optional.of(channel));
        when(modules.isEnabled(companyId, CompanyModule.CATALOG)).thenReturn(true);
        when(modules.isEnabled(companyId, CompanyModule.SALES)).thenReturn(true);
        when(modules.isEnabled(companyId, CompanyModule.INVENTORY)).thenReturn(true);
        when(catalog.getById(companyId, camiseta.id())).thenReturn(camiseta);
    }

    private CatalogItemResponse item(String name, CatalogItemType type, String price, int quantity) {
        return new CatalogItemResponse(UUID.randomUUID(), companyId, type, name, null, "Roupas",
                new BigDecimal(price), "BRL", null, null, 0, quantity, true, null, null);
    }

    private AgentToolSession session() {
        return new AgentToolSession(companyId, UUID.randomUUID(), conversation.getId(), contactId,
                conversation.getExternalPhone(), "Ana", UUID.randomUUID());
    }

    private String run(String tool, Map<String, Object> args) {
        return provider.execute(session(), new AiProvider.ToolCall("c1", tool, args));
    }

    private Map<String, Object> order(int quantity) {
        return Map.of("nome", "Ana Souza", "entrega", "retirada",
                "itens", List.of(Map.of("id", camiseta.id().toString(), "quantidade", quantity)));
    }

    @Test
    void sohABuscaRodaNoTeste() {
        assertTrue(provider.readOnly(CatalogSaleToolProvider.SEARCH));
        org.junit.jupiter.api.Assertions.assertFalse(provider.readOnly(CatalogSaleToolProvider.ORDER));
    }

    @Test
    void exigeCatalogoEVendas() {
        assertTrue(provider.isAvailable(mock(AgentConfig.class), session()));
        when(modules.isEnabled(companyId, CompanyModule.SALES)).thenReturn(false);
        assertFalse(provider.isAvailable(mock(AgentConfig.class), session()));
    }

    @Test
    void consultaMostraIdPrecoEEstoque() {
        when(catalog.list(companyId, "camiseta", null, true, 0, CatalogSaleToolProvider.SEARCH_LIMIT))
                .thenReturn(PageResponse.of(List.of(camiseta), 0, 10, 1));

        String result = run(CatalogSaleToolProvider.SEARCH, Map.of("busca", "camiseta"));

        assertTrue(result.contains("id=" + camiseta.id()));
        assertTrue(result.contains("R$ 89,90"));
        assertTrue(result.contains("estoque: 3"));
    }

    @Test
    void semResultadoMostraOCatalogoParaOAgenteEscolher() {
        when(catalog.list(companyId, "dinossauro", null, true, 0, CatalogSaleToolProvider.SEARCH_LIMIT))
                .thenReturn(PageResponse.of(List.of(), 0, 10, 0));
        when(catalog.list(companyId, null, null, true, 0, CatalogSaleToolProvider.SEARCH_LIMIT))
                .thenReturn(PageResponse.of(List.of(camiseta), 0, 10, 1));

        String result = run(CatalogSaleToolProvider.SEARCH, Map.of("busca", "dinossauro"));

        assertTrue(result.contains("Nada com \"dinossauro\""));
        assertTrue(result.contains("id=" + camiseta.id()));
    }

    @Test
    void catalogoVazioAvisa() {
        when(catalog.list(any(), any(), any(), anyBoolean(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 10, 0));

        assertTrue(run(CatalogSaleToolProvider.SEARCH, Map.of("busca", "x")).contains("vazio"));
    }

    @Test
    void buscaMostraADescricaoParaOAgenteExplicarOItem() {
        CatalogItemResponse modulo = new CatalogItemResponse(UUID.randomUUID(), companyId,
                CatalogItemType.PRODUCT, "Módulo Financeiro", "Contas a pagar e receber,\n fluxo de caixa.",
                "Módulos", new BigDecimal("99.90"), "BRL", "MODULO-FINANCE", null, 0, 0, true, null, null);

        String line = CatalogSaleToolProvider.line(modulo, false);

        assertTrue(line.contains("Contas a pagar e receber, fluxo de caixa."));
        assertTrue(line.contains("R$ 99,90"));
    }

    @Test
    void descricaoLongaEhCortadaNaBusca() {
        CatalogItemResponse longo = new CatalogItemResponse(UUID.randomUUID(), companyId,
                CatalogItemType.PRODUCT, "Item", "x".repeat(500), null, new BigDecimal("1.00"), "BRL",
                null, null, 0, 0, true, null, null);

        String line = CatalogSaleToolProvider.line(longo, false);

        assertTrue(line.endsWith("x".repeat(CatalogSaleToolProvider.DESCRIPTION_LIMIT) + "…"));
    }

    @Test
    void semModuloEstoqueNaoMostraNemBarraPeloSaldo() {
        when(modules.isEnabled(companyId, CompanyModule.INVENTORY)).thenReturn(false);
        when(orders.create(eq(companyId), any(), any())).thenReturn(view());

        String result = run(CatalogSaleToolProvider.ORDER, order(10));

        assertTrue(result.contains("Pedido nº 7"));
        assertFalse(CatalogSaleToolProvider.line(camiseta, false).contains("estoque"));
    }

    @Test
    void pedidoUsaPrecoDoCatalogoEContatoDaConversa() {
        when(orders.create(eq(companyId), any(), any())).thenReturn(view());

        String result = run(CatalogSaleToolProvider.ORDER, order(2));

        assertTrue(result.contains("Pedido nº 7"));
        ArgumentCaptor<OrderRequest> request = ArgumentCaptor.forClass(OrderRequest.class);
        verify(orders).create(eq(companyId), request.capture(), any());
        assertEquals(contactId, request.getValue().contactId());
        assertEquals("PICKUP", request.getValue().fulfillment());
        assertEquals(new BigDecimal("89.90"), request.getValue().items().get(0).unitPrice());
        assertEquals(new BigDecimal("2.00"), request.getValue().items().get(0).quantity());
    }

    @Test
    void semEstoqueSuficienteNaoRegistra() {
        String result = run(CatalogSaleToolProvider.ORDER, order(5));

        assertTrue(result.contains("só tem 3 em estoque"));
        verify(orders, never()).create(any(), any(), any());
    }

    @Test
    void produtoSobEncomendaVendeSemOlharOEstoque() {
        CatalogItemResponse topo = new CatalogItemResponse(UUID.randomUUID(), companyId, CatalogItemType.PRODUCT,
                "Topo de bolo", null, null, new BigDecimal("45.00"), "BRL", null, null, 0, 0, true, null, null,
                true);
        when(catalog.getById(companyId, topo.id())).thenReturn(topo);
        when(orders.create(eq(companyId), any(), any())).thenReturn(view());

        String result = run(CatalogSaleToolProvider.ORDER, Map.of("nome", "Ana", "entrega", "retirada",
                "itens", List.of(Map.of("id", topo.id().toString(), "quantidade", 20))));

        assertTrue(result.contains("Pedido nº 7"));
        String line = CatalogSaleToolProvider.line(topo, true);
        assertTrue(line.contains("sob encomenda"));
        assertFalse(line.contains("estoque: 0"));
    }

    @Test
    void itemForaDoCatalogoNaoRegistra() {
        Map<String, Object> args = Map.of("nome", "Ana", "entrega", "retirada",
                "itens", List.of(Map.of("id", UUID.randomUUID().toString(), "quantidade", 1)));
        when(catalog.getById(eq(companyId), any())).thenThrow(new IllegalArgumentException("não existe"));

        String result = run(CatalogSaleToolProvider.ORDER, args);

        assertTrue(result.contains("não está no catálogo"));
        assertTrue(result.contains("passe para a equipe"));
        verify(orders, never()).create(any(), any(), any());
    }

    @Test
    void entregaLevaATaxaEPedidoAtualizaOValorDoNegocio() {
        com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase deals =
                mock(com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase.class);
        provider.setOpportunities(deals);
        com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse open =
                mock(com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse.class);
        UUID dealId = UUID.randomUUID();
        when(open.id()).thenReturn(dealId);
        when(deals.search(eq(companyId), any(), any(), eq(contactId), any(), any(), anyInt()))
                .thenReturn(List.of(open));
        when(orders.create(eq(companyId), any(), any())).thenReturn(view());

        String result = run(CatalogSaleToolProvider.ORDER, Map.of("nome", "Ana", "entrega", "entrega",
                "endereco", "Rua A, 1", "taxa_entrega", 15,
                "itens", List.of(Map.of("id", camiseta.id().toString(), "quantidade", 2))));

        assertTrue(result.contains("valor do negócio foi atualizado"));
        ArgumentCaptor<OrderRequest> request = ArgumentCaptor.forClass(OrderRequest.class);
        verify(orders).create(eq(companyId), request.capture(), any());
        assertEquals(0, new BigDecimal("15").compareTo(request.getValue().deliveryFee()));
        verify(deals).update(eq(companyId), eq(dealId),
                org.mockito.ArgumentMatchers.argThat(r -> new BigDecimal("179.80").compareTo(r.value()) == 0),
                any());
    }

    private OrderView view() {
        return new OrderView(UUID.randomUUID(), 7, contactId, "Ana Souza", null, "PICKUP", null, null, false, "NEW",
                new BigDecimal("179.80"), BigDecimal.ZERO, new BigDecimal("179.80"), null, null, null, null, List.of());
    }

    @Test
    void linhaMostraAUnidadeDoPreco() {
        CatalogItemResponse kit = new CatalogItemResponse(UUID.randomUUID(), companyId,
                CatalogItemType.PRODUCT, "Lembrancinha (kit 20 un.)", null, null, new BigDecimal("120.00"), "BRL",
                null, "PACOTE", 0, 0, true, null, null);

        assertTrue(CatalogSaleToolProvider.line(kit, false).contains("120,00 por pacote"));
        assertEquals("ml", CatalogSaleToolProvider.unitLabel("MILILITROS"));
        org.junit.jupiter.api.Assertions.assertNull(CatalogSaleToolProvider.unitLabel(" "));
    }
}
