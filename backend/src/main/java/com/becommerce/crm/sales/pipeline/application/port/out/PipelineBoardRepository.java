package com.becommerce.crm.sales.pipeline.application.port.out;

import com.becommerce.crm.sales.pipeline.application.dto.BoardCard;
import com.becommerce.crm.sales.pipeline.application.dto.BoardFilter;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineSettings;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Quadro do funil: cartões, ordem nas colunas, numeração e configuração. */
public interface PipelineBoardRepository {

    /** Cartão com os totais da coluna dele ({@code column}: id da etapa, WON ou LOST). */
    record Row(String column, long total, BigDecimal value, long stale, BoardCard card) {
    }

    /** Segura o funil até o fim da transação: mudanças no quadro acontecem uma por vez. */
    void lockByOpportunity(UUID companyId, UUID opportunityId);

    void lockPipeline(UUID companyId, UUID pipelineId);

    /** Dá à oportunidade o próximo número da empresa. */
    void assignNumber(UUID companyId, UUID opportunityId);

    /** Põe a oportunidade logo abaixo de {@code afterId} (ou no topo). {@code enteredAt} só quando muda de etapa. */
    void place(UUID companyId, UUID opportunityId, UUID stageId, UUID afterId, LocalDateTime enteredAt);

    /** Até {@code limit} cartões por coluna; ganhas e perdidas só a partir de {@code closedSince}. */
    List<Row> find(UUID companyId, UUID pipelineId, BoardFilter filter, LocalDateTime now,
                   LocalDateTime closedSince, int limit);

    PipelineSettings settings(UUID companyId, UUID pipelineId);

    void saveSettings(UUID companyId, UUID pipelineId, PipelineSettings settings);
}
