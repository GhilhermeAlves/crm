package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.finance.transaction.application.service.FinancialTransactionChangedEvent;
import com.becommerce.crm.shared.event.FunnelSignal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

/**
 * Liga agenda, orçamento e financeiro ao funil. Roda DEPOIS do commit de quem gerou o fato
 * (rollback na origem não move nada) e nunca propaga erro para a origem.
 */
@Component
public class PipelineAutomationListener {

    private static final Logger log = LoggerFactory.getLogger(PipelineAutomationListener.class);

    private final PipelineAutomationService automation;

    public PipelineAutomationListener(PipelineAutomationService automation) {
        this.automation = automation;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(FunnelSignal signal) {
        try {
            automation.handle(signal);
        } catch (RuntimeException e) {
            log.warn("Funil automático falhou ({}, company={}): {}", signal.kind(), signal.companyId(),
                    e.getMessage());
        }
    }

    /** Pagamento baixado: ganha o negócio quando o orçamento aprovado do lançamento está todo quitado. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(FinancialTransactionChangedEvent event) {
        if (event.kind() != FinancialTransactionChangedEvent.Kind.PAID) {
            return;
        }
        try {
            automation.settledBudget(event.companyId(), event.transactionId()).ifPresent(row -> {
                UUID budgetId = (UUID) row.get("budget_id");
                automation.handle(FunnelSignal.of(event.companyId(), FunnelSignal.Kind.PAYMENT_SETTLED,
                        (UUID) row.get("contact_id"), null, "budget:" + budgetId + ":PAID"));
            });
        } catch (RuntimeException e) {
            log.warn("Funil automático (pagamento) falhou (company={}): {}", event.companyId(), e.getMessage());
        }
    }
}
