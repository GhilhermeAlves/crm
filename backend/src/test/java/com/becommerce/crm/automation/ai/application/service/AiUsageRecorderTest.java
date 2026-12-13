package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiModelPricingRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiUsageLedgerRepository;
import com.becommerce.crm.automation.ai.domain.AiModelPricing;
import com.becommerce.crm.automation.ai.domain.AiUsageEntry;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AiUsageRecorderTest {

    private final UUID companyId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final AiUsageLedgerRepository ledger = mock(AiUsageLedgerRepository.class);
    private final AiModelPricingRepository pricing = mock(AiModelPricingRepository.class);
    private final AiBudgetGuardService budgetGuard = mock(AiBudgetGuardService.class);
    private final AiUsageRecorder recorder = new AiUsageRecorder(ledger, pricing, budgetGuard);

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void recordsUsageWithCalculatedCost() {
        AiModelPricing modelPricing = new AiModelPricing(
                "gpt-4o-mini", new BigDecimal("0.15"), new BigDecimal("0.60"), new BigDecimal("5.00"));
        when(pricing.find("gpt-4o-mini")).thenReturn(Optional.of(modelPricing));

        recorder.record(companyId, userId, AiUsageSource.COPILOT, "copilot.test",
                "gpt-4o-mini", 1_000_000, 1_000_000, "ref-1");

        ArgumentCaptor<AiUsageEntry> captor = ArgumentCaptor.forClass(AiUsageEntry.class);
        verify(ledger).record(captor.capture());
        AiUsageEntry entry = captor.getValue();
        assertEquals(companyId, entry.companyId());
        assertEquals(userId, entry.userId());
        assertEquals(AiUsageSource.COPILOT, entry.source());
        assertEquals("copilot.test", entry.feature());
        assertEquals("gpt-4o-mini", entry.model());
        assertEquals(1_000_000, entry.inputTokens());
        assertEquals(1_000_000, entry.outputTokens());
        assertEquals(new BigDecimal("3.750000"), entry.costBrl());
        assertEquals("ref-1", entry.refId());
        verify(budgetGuard).check(companyId);
    }

    @Test
    void recordsUsageWithoutCostWhenModelIsUnknown() {
        when(pricing.find("unknown-model")).thenReturn(Optional.empty());

        recorder.record(companyId, null, AiUsageSource.MEDIA, "media.test",
                "unknown-model", 10, 20, null);

        ArgumentCaptor<AiUsageEntry> captor = ArgumentCaptor.forClass(AiUsageEntry.class);
        verify(ledger).record(captor.capture());
        assertNull(captor.getValue().costBrl());
        verify(budgetGuard).check(companyId);
    }

    @Test
    void recordsUsageWithoutCostWhenPricingLookupFails() {
        when(pricing.find("gpt-4o-mini"))
                .thenThrow(new IllegalStateException("pricing down"));

        recorder.record(companyId, null, AiUsageSource.COPILOT, "copilot.test",
                "gpt-4o-mini", 1, 2, null);

        ArgumentCaptor<AiUsageEntry> captor = ArgumentCaptor.forClass(AiUsageEntry.class);
        verify(ledger).record(captor.capture());
        assertNull(captor.getValue().costBrl());
    }

    @Test
    void ledgerFailureNeverBreaksTheAiResponse() {
        doThrow(new IllegalStateException("db down")).when(ledger).record(any());

        assertDoesNotThrow(() -> recorder.record(companyId, null, AiUsageSource.AGENT, "agent.test",
                "gpt-4o-mini", 1, 2, null));
    }

    @Test
    void skipsEverythingWhenCompanyIsMissing() {
        recorder.record(null, userId, AiUsageSource.ASSISTANT, "assistant.test",
                "gpt-4o-mini", 1, 2, null);

        verifyNoInteractions(ledger, pricing, budgetGuard);
    }

    @Test
    void restoresPreviousTenantContextAfterRecording() {
        UUID previous = UUID.randomUUID();
        TenantContext.setCompanyId(previous);

        recorder.record(companyId, null, AiUsageSource.ASSISTANT, "assistant.test",
                "gpt-4o-mini", 1, 2, null);

        assertEquals(previous, TenantContext.getCompanyId());
        verify(ledger).record(any());
    }

    @Test
    void keepsRecordingTenantWhileCheckingBudget() {
        UUID previous = UUID.randomUUID();
        TenantContext.setCompanyId(previous);
        UUID[] tenantDuringCheck = new UUID[1];
        doAnswer(invocation -> {
            tenantDuringCheck[0] = TenantContext.getCompanyId();
            return null;
        }).when(budgetGuard).check(companyId);

        recorder.record(companyId, null, AiUsageSource.COPILOT, "copilot.test",
                "gpt-4o-mini", 1, 2, null);

        assertEquals(companyId, tenantDuringCheck[0]);
        assertEquals(previous, TenantContext.getCompanyId());
    }

    @Test
    void clearsCompanyFromContextWhenItWasAbsent() {
        TenantContext.clear();

        recorder.record(companyId, null, AiUsageSource.ASSISTANT, "assistant.test",
                "gpt-4o-mini", 1, 2, null);

        assertNull(TenantContext.getCompanyId());
    }

    @Test
    void doesNotCheckBudgetWhenLedgerWriteFails() {
        doThrow(new IllegalStateException("db down")).when(ledger).record(any());

        recorder.record(companyId, null, AiUsageSource.ASSISTANT, "assistant.test",
                "gpt-4o-mini", 1, 2, null);

        verify(budgetGuard, never()).check(companyId);
    }
}
