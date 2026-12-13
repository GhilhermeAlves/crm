package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiCompanyBudgetRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiUsageLedgerRepository;
import com.becommerce.crm.automation.ai.domain.AiBudgetStatus;
import com.becommerce.crm.automation.ai.domain.AiCompanyBudget;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiBudgetGuardServiceTest {

    private final UUID companyId = UUID.randomUUID();
    private final AiUsageLedgerRepository ledger = mock(AiUsageLedgerRepository.class);
    private final AiCompanyBudgetRepository budgets = mock(AiCompanyBudgetRepository.class);
    private final AiBudgetGuardService guard = new AiBudgetGuardService(ledger, budgets);

    @Test
    void underAllowanceDoesNotAlert() {
        when(ledger.sumCostBrl(eq(companyId), any(), any())).thenReturn(new BigDecimal("10.00"));
        when(budgets.find(companyId)).thenReturn(Optional.of(
                new AiCompanyBudget(companyId, new BigDecimal("0"), new BigDecimal("100.00"),
                        new BigDecimal("0"), false)));

        AiBudgetStatus status = guard.check(companyId);

        assertEquals(new BigDecimal("10.00"), status.spentThisMonthBrl());
        assertEquals(new BigDecimal("100.00"), status.monthlyAllowanceBrl());
        assertFalse(status.exceeded());
    }

    @Test
    void atOrAboveAllowanceAlerts() {
        when(ledger.sumCostBrl(eq(companyId), any(), any())).thenReturn(new BigDecimal("100.00"));
        when(budgets.find(companyId)).thenReturn(Optional.of(
                new AiCompanyBudget(companyId, new BigDecimal("0"), new BigDecimal("100.00"),
                        new BigDecimal("0"), false)));

        assertTrue(guard.check(companyId).exceeded());
    }

    @Test
    void noConfiguredBudgetDoesNotAlert() {
        when(ledger.sumCostBrl(eq(companyId), any(), any())).thenReturn(new BigDecimal("500.00"));
        when(budgets.find(companyId)).thenReturn(Optional.empty());

        AiBudgetStatus status = guard.check(companyId);

        assertEquals(new BigDecimal("500.00"), status.spentThisMonthBrl());
        assertNull(status.monthlyAllowanceBrl());
        assertFalse(status.exceeded());
    }

    @Test
    void zeroAllowanceMeansNotConfigured() {
        when(ledger.sumCostBrl(eq(companyId), any(), any())).thenReturn(new BigDecimal("500.00"));
        when(budgets.find(companyId)).thenReturn(Optional.of(
                new AiCompanyBudget(companyId, new BigDecimal("0"), new BigDecimal("0"),
                        new BigDecimal("0"), false)));

        assertFalse(guard.check(companyId).exceeded());
    }

    @Test
    void repositoryFailureNeverBreaksTheAiResponse() {
        when(ledger.sumCostBrl(eq(companyId), any(), any())).thenThrow(new IllegalStateException("db down"));

        AiBudgetStatus status = guard.check(companyId);

        assertEquals(companyId, status.companyId());
        assertNull(status.spentThisMonthBrl());
        assertFalse(status.exceeded());
    }

    @Test
    void nullCompanyReturnsEmptyStatus() {
        AiBudgetStatus status = guard.check(null);

        assertNull(status.companyId());
        assertFalse(status.exceeded());
    }
}
