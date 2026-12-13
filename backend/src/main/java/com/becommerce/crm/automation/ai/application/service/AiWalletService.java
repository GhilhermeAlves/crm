package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiCompanyBudgetRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiUsageLedgerRepository;
import com.becommerce.crm.automation.ai.application.dto.AiWalletResponse;
import com.becommerce.crm.automation.ai.application.dto.AiWalletUpdateRequest;
import com.becommerce.crm.automation.ai.domain.AiCompanyBudget;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

/**
 * Carteira única de IA: resumo do saldo/teto e registro de consumo da empresa e
 * do usuário. Os limites em si são usados pelo {@link AiBudgetGuardService}.
 */
@Service
public class AiWalletService {

    private static final String PIPELINE_FEATURE_PREFIX = "copilot.pipeline";
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private final AiCompanyBudgetRepository budgets;
    private final AiUsageLedgerRepository ledger;

    public AiWalletService(AiCompanyBudgetRepository budgets, AiUsageLedgerRepository ledger) {
        this.budgets = budgets;
        this.ledger = ledger;
    }

    @Transactional(readOnly = true)
    public AiWalletResponse summary(UUID companyId, UUID userId) {
        try {
            TenantContext.setCompanyId(companyId);
            MonthWindow month = MonthWindow.now();
            DayWindow day = DayWindow.now();

            Optional<AiCompanyBudget> found = budgets.find(companyId);
            BigDecimal available = found.map(AiCompanyBudget::availableBalanceBrl).orElse(null);
            BigDecimal allowance = found.map(AiCompanyBudget::monthlyAllowanceBrl).orElse(null);
            BigDecimal pipelineLimit = found.map(AiCompanyBudget::pipelineLimitBrl).orElse(null);
            boolean hardBlock = found.map(AiCompanyBudget::hardBlockEnabled).orElse(false);

            BigDecimal spent = money(ledger.sumCostBrl(companyId, month.from(), month.to()));
            BigDecimal pipelineSpent = money(ledger.sumCostBrlByFeaturePrefix(
                    companyId, PIPELINE_FEATURE_PREFIX, month.from(), month.to()));
            BigDecimal todayCompany = money(ledger.sumCostBrl(companyId, day.from(), day.to()));
            BigDecimal todayUser = money(ledger.sumCostBrlByUser(companyId, userId, day.from(), day.to()));

            BigDecimal remaining = allowance == null ? null
                    : allowance.subtract(spent).max(BigDecimal.ZERO);
            boolean pipelineBlocked = pipelineLimit != null
                    && (pipelineLimit.signum() <= 0 || pipelineSpent.compareTo(pipelineLimit) >= 0);

            return new AiWalletResponse(companyId, available, allowance, spent, remaining, pipelineLimit,
                    pipelineSpent, pipelineBlocked, hardBlock, todayCompany, todayUser);
        } finally {
            TenantContext.clear();
        }
    }

    @Transactional
    public AiWalletResponse update(UUID companyId, UUID userId, AiWalletUpdateRequest request) {
        try {
            TenantContext.setCompanyId(companyId);
            AiCompanyBudget current = budgets.find(companyId)
                    .orElse(new AiCompanyBudget(companyId, BigDecimal.ZERO, BigDecimal.ZERO,
                            BigDecimal.ZERO, false));

            AiCompanyBudget merged = new AiCompanyBudget(
                    companyId,
                    pick(request.availableBalanceBrl(), current.availableBalanceBrl()),
                    pick(request.monthlyAllowanceBrl(), current.monthlyAllowanceBrl()),
                    pick(request.pipelineLimitBrl(), current.pipelineLimitBrl()),
                    request.hardBlockEnabled() != null ? request.hardBlockEnabled() : current.hardBlockEnabled());
            budgets.save(merged);
        } finally {
            TenantContext.clear();
        }
        return summary(companyId, userId);
    }

    private static BigDecimal pick(BigDecimal value, BigDecimal current) {
        return value != null ? value : current;
    }

    private static BigDecimal money(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private record MonthWindow(Instant from, Instant to) {
        static MonthWindow now() {
            YearMonth month = YearMonth.now(ZONE);
            return new MonthWindow(
                    month.atDay(1).atStartOfDay(ZONE).toInstant(),
                    month.plusMonths(1).atDay(1).atStartOfDay(ZONE).toInstant());
        }
    }

    private record DayWindow(Instant from, Instant to) {
        static DayWindow now() {
            LocalDate today = LocalDate.now(ZONE);
            return new DayWindow(
                    today.atStartOfDay(ZONE).toInstant(),
                    today.plusDays(1).atStartOfDay(ZONE).toInstant());
        }
    }
}
