package com.becommerce.crm.sales.pipeline.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Entrada automática de quem escreve. {@code channelIds} vazio vale para todos os canais.
 * {@code onlyNew}: só quem ainda não estava no cadastro. {@code repeatDays}: depois de ganhar ou
 * perder, quantos dias esperar para abrir outro cartão da mesma pessoa.
 */
public record EntryRule(
        boolean enabled,
        @NotNull(message = "Escolha para onde vai quem escrever.")
        Target target,
        List<@NotNull UUID> channelIds,
        boolean onlyNew,
        @Min(value = 0, message = "Os dias para um novo cartão devem ser de 0 a 365.")
        @Max(value = 365, message = "Os dias para um novo cartão devem ser de 0 a 365.")
        int repeatDays,
        @DecimalMin(value = "0.01", message = "O valor inicial deve ser maior que zero.")
        @DecimalMax(value = "9999999999.99", message = "O valor inicial é alto demais.")
        BigDecimal defaultValue,
        UUID assignedTo) {

    public enum Target { LEAD, OPPORTUNITY }

    public static final EntryRule OFF = new EntryRule(false, Target.LEAD, List.of(), true, 30, null, null);

    /**
     * Toda conversa de entrada vira lead, sem IA: quando nenhuma regra ligada cobre o canal, vale esta,
     * no primeiro funil ativo. Assim o funil enche mesmo com o módulo de IA desligado.
     */
    public static final EntryRule DEFAULT = new EntryRule(true, Target.LEAD, List.of(), false, 30, null, null);

    public EntryRule {
        channelIds = channelIds == null ? List.of() : channelIds;
    }

    @JsonIgnore
    @AssertTrue(message = "Informe o valor inicial das oportunidades.")
    public boolean isValueInformed() {
        return target != Target.OPPORTUNITY || defaultValue != null;
    }
}
