package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.StockWaitlistRepository;
import com.becommerce.crm.masterdata.catalog.application.dto.CatalogItemResponse;
import com.becommerce.crm.masterdata.catalog.application.service.CatalogService;
import com.becommerce.crm.masterdata.catalog.domain.CatalogItemType;
import com.becommerce.crm.masterdata.company.application.service.CompanyModulesService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StockWaitlistToolProviderTest {

    private final StockWaitlistRepository waitlist = mock(StockWaitlistRepository.class);
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final CatalogService catalog = mock(CatalogService.class);
    private final StockWaitlistToolProvider provider = new StockWaitlistToolProvider(waitlist, conversations,
            catalog, mock(CompanyModulesService.class));

    private final UUID companyId = UUID.randomUUID();
    private final UUID conversationId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();

    private CatalogItemResponse product(int quantity, boolean madeToOrder) {
        return new CatalogItemResponse(UUID.randomUUID(), companyId, CatalogItemType.PRODUCT, "Kit brinde", null,
                null, new BigDecimal("39.90"), "BRL", null, null, 0, quantity, true, null, null, madeToOrder);
    }

    private String run(CatalogItemResponse item, Object quantity) {
        when(catalog.getById(companyId, item.id())).thenReturn(item);
        when(conversations.findById(conversationId)).thenReturn(Optional.empty());
        AgentToolSession session = new AgentToolSession(companyId, UUID.randomUUID(), conversationId, contactId,
                "5534999998888", "Raquel", UUID.randomUUID());
        return provider.execute(session, new AiProvider.ToolCall("c1", StockWaitlistToolProvider.NOTIFY,
                Map.of("id", item.id().toString(), "quantidade", quantity)));
    }

    @Test
    void semSaldoGuardaOAviso() {
        CatalogItemResponse kit = product(10, false);

        String result = run(kit, 20);

        assertTrue(result.contains("voltar ao estoque"));
        verify(waitlist).add(companyId, kit.id(), conversationId, contactId, 20);
    }

    @Test
    void sobEncomendaNaoPrecisaDeAviso() {
        String result = run(product(0, true), 20);

        assertTrue(result.contains("sob encomenda"));
        verify(waitlist, never()).add(any(), any(), any(), any(), any());
    }

    @Test
    void comSaldoSuficienteSegueOPedido() {
        String result = run(product(30, false), 20);

        assertTrue(result.contains("pode seguir com o pedido"));
        verify(waitlist, never()).add(any(), any(), any(), any(), any());
    }
}
