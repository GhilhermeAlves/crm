package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiCompanyBudgetRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiUsageLedgerRepository;
import com.becommerce.crm.automation.ai.domain.AiBudgetExceededException;
import com.becommerce.crm.automation.ai.domain.AiBudgetStatus;
import com.becommerce.crm.automation.ai.domain.AiCompanyBudget;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

/**
 * Guarda de orçamento de IA. {@link #check(UUID)} mantém o monitoramento brando
 * da Fase 1 (apenas loga). A partir da Fase 2, {@link #assertCanSpend} bloqueia
 * de verdade ANTES da chamada ao provider:
 *
 * <ul>
 *   <li>hard block: saldo zerado ou teto mensal atingido →
 *       {@link AiBudgetExceededException.Reason#HARD_BLOCK} (HTTP 402);</li>
 *   <li>pipeline: limite do pipeline &lt;= 0 ou esgotado →
 *       {@link AiBudgetExceededException.Reason#PIPELINE_LIMIT} (HTTP 429).</li>
 * </ul>
 *
 * <p>Toda falha de leitura é "fail-open": um erro de banco na checagem não pode
 * derrubar a IA. Somente as exceções de bloqueio são propagadas.</p>
 */
@Service
public class AiBudgetGuardService {

    private static final Logger log = LoggerFactory.getLogger(AiBudgetGuardService.class);

    private static final String PIPELINE_FEATURE_PREFIX = "copilot.pipeline";

    private final AiUsageLedgerRepository ledger;
    private final AiCompanyBudgetRepository budgets;

    public AiBudgetGuardService(AiUsageLedgerRepository ledger, AiCompanyBudgetRepository budgets) {
        this.ledger = ledger;
        this.budgets = budgets;
    }

    /** Checagem branda (Fase 1): apenas informa, nunca bloqueia. */
    public AiBudgetStatus check(UUID companyId) {
        if (companyId == null) {
            return new AiBudgetStatus(null, null, null, false, false);
        }
        try {
            MonthWindow month = MonthWindow.now();
            BigDecimal spent = money(ledger.sumCostBrl(companyId, month.from(), month.to()));

            Optional<AiCompanyBudget> found = budgets.find(companyId);
            if (found.isEmpty()) {
                return new AiBudgetStatus(companyId, spent, null, false, false);
            }

            BigDecimal allowance = found.get().monthlyAllowanceBrl();
            boolean configured = allowance != null && allowance.signum() > 0;
            boolean exceeded = configured && spent.compareTo(allowance) >= 0;
            if (exceeded) {
                log.warn("Orçamento mensal de IA atingido (company={}, gasto={}, limite={}).",
                        companyId, spent, allowance);
            }
            return new AiBudgetStatus(companyId, spent, allowance, configured, exceeded);
        } catch (RuntimeException e) {
            log.warn("Falha ao checar orçamento de IA (company={}): {}", companyId, e.getMessage());
            return new AiBudgetStatus(companyId, null, null, false, false);
        }
    }

    /**
     * Bloqueio real antes da chamada ao provider. Não faz nada quando a empresa
     * não tem orçamento configurado. {@code source}/{@code feature} contextualizam
     * a regra de pipeline.
     */
    public void assertCanSpend(UUID companyId, AiUsageSource source, String feature) {
        if (companyId == null) {
            return;
        }
        UUID previous = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            Optional<AiCompanyBudget> found = budgets.find(companyId);
            if (found.isEmpty()) {
                return;
            }
            AiCompanyBudget budget = found.get();
            MonthWindow month = MonthWindow.now();
            BigDecimal spent = money(ledger.sumCostBrl(companyId, month.from(), month.to()));

            if (budget.hardBlockEnabled() && isHardBlocked(budget, spent)) {
                throw AiBudgetExceededException.hardBlock();
            }

            if (isPipelineFeature(feature)) {
                BigDecimal limit = budget.pipelineLimitBrl();
                if (limit == null || limit.signum() <= 0) {
                    throw AiBudgetExceededException.pipelineLimit();
                }
                BigDecimal pipelineSpent = money(ledger.sumCostBrlByFeaturePrefix(
                        companyId, PIPELINE_FEATURE_PREFIX, month.from(), month.to()));
                if (pipelineSpent.compareTo(limit) >= 0) {
                    throw AiBudgetExceededException.pipelineLimit();
                }
            }
        } catch (AiBudgetExceededException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("Falha ao aplicar bloqueio de orçamento de IA (company={}, source={}, feature={}): {}",
                    companyId, source, feature, e.getMessage());
        } finally {
            if (previous != null) {
                TenantContext.setCompanyId(previous);
            } else {
                TenantContext.clearCompanyId();
            }
        }
    }

    private static boolean isHardBlocked(AiCompanyBudget budget, BigDecimal spent) {
        BigDecimal balance = budget.availableBalanceBrl();
        if (balance != null && balance.signum() <= 0) {
            return true;
        }
        BigDecimal allowance = budget.monthlyAllowanceBrl();
        return allowance != null && allowance.signum() > 0 && spent.compareTo(allowance) >= 0;
    }

    private static boolean isPipelineFeature(String feature) {
        return feature != null && feature.startsWith(PIPELINE_FEATURE_PREFIX);
    }

    private static BigDecimal money(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private record MonthWindow(Instant from, Instant to) {
        static MonthWindow now() {
            ZoneId zone = ZoneId.systemDefault();
            YearMonth month = YearMonth.now(zone);
            return new MonthWindow(
                    month.atDay(1).atStartOfDay(zone).toInstant(),
                    month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant());
        }
    }
}
