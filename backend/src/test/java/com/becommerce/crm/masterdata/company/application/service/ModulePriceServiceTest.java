package com.becommerce.crm.masterdata.company.application.service;

import com.becommerce.crm.masterdata.company.application.port.output.ModulePriceRepository;
import com.becommerce.crm.masterdata.company.domain.CompanyModule;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ModulePriceServiceTest {

    private final ModulePriceRepository repository = mock(ModulePriceRepository.class);
    private final ModulePriceService service = new ModulePriceService(repository);
    private final UUID inviter = UUID.randomUUID();

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void readsModulesAndPlansFromTheInvitersCatalog() {
        Map<String, Integer> codes = new HashMap<>();
        codes.put("MODULO-FINANCE", 9990);
        codes.put("MODULO-AI_AGENT", null);
        codes.put("MODULO-NAO_EXISTE", 100);
        codes.put("PLANO-STARTER", 19900);
        when(repository.findCatalogPrices(inviter)).thenReturn(codes);

        ModulePriceService.CatalogPrices prices = service.pricesOf(inviter);

        assertEquals(9990, prices.modules().get(CompanyModule.FINANCE));
        assertTrue(prices.modules().containsKey(CompanyModule.AI_AGENT));
        assertNull(prices.modules().get(CompanyModule.AI_AGENT));
        assertEquals(2, prices.modules().size());
        assertTrue(prices.hasPlan("starter"));
        assertEquals(19900, prices.plan("starter"));
        assertFalse(prices.hasPlan("essential"));
    }

    @Test
    void restoresTheCallersTenantAfterReading() {
        UUID caller = UUID.randomUUID();
        TenantContext.setCompanyId(caller);
        when(repository.findCatalogPrices(any())).thenAnswer(inv -> {
            assertEquals(inviter, TenantContext.getCompanyId());
            return Map.of();
        });

        service.pricesOf(inviter);

        assertEquals(caller, TenantContext.getCompanyId());
    }
}
