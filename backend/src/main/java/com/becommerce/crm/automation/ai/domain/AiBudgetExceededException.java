package com.becommerce.crm.automation.ai.domain;

/**
 * Bloqueio de consumo de IA. Lançada ANTES da chamada ao provider quando o
 * orçamento da empresa não permite gastar:
 *
 * <ul>
 *   <li>{@link Reason#HARD_BLOCK} — saldo zerado ou teto mensal atingido com
 *       bloqueio rígido habilitado → HTTP 402 Payment Required.</li>
 *   <li>{@link Reason#PIPELINE_LIMIT} — automação do Léo no pipeline sem verba
 *       (limite de pipeline &lt;= 0 ou já esgotado) → HTTP 429 Too Many Requests
 *       com mensagem amigável.</li>
 * </ul>
 */
public class AiBudgetExceededException extends RuntimeException {

    public enum Reason {
        HARD_BLOCK,
        PIPELINE_LIMIT
    }

    private final Reason reason;

    public AiBudgetExceededException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public static AiBudgetExceededException hardBlock() {
        return new AiBudgetExceededException(Reason.HARD_BLOCK,
                "O saldo de IA da empresa está esgotado. Fale com o administrador para recarregar "
                        + "ou ajustar o orçamento.");
    }

    public static AiBudgetExceededException pipelineLimit() {
        return new AiBudgetExceededException(Reason.PIPELINE_LIMIT,
                "A automação do Léo no pipeline está sem verba configurada. "
                        + "Ajuste o limite de IA do pipeline para voltar a usar.");
    }
}
