package com.becommerce.crm.sales.task.application.port.out;

import com.becommerce.crm.sales.task.application.dto.TaskBoardFilter;
import com.becommerce.crm.sales.task.application.dto.TaskBoardItem;
import com.becommerce.crm.sales.task.application.dto.TaskBoardResponse.Counts;
import com.becommerce.crm.sales.task.application.dto.TaskSummaryResponse.Member;
import com.becommerce.crm.sales.task.domain.TaskBucket;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Consultas da tela de atividades. {@code now} é o horário da empresa. */
public interface TaskBoardRepository {

    /** Fuso configurado pela empresa, ou nulo. */
    String timezone(UUID companyId);

    Counts count(UUID companyId, TaskBoardFilter filter, LocalDateTime now);

    List<TaskBoardItem> find(UUID companyId, TaskBoardFilter filter, TaskBucket bucket, LocalDateTime now,
                             int limit, int offset);

    List<Member> members(UUID companyId, LocalDateTime now);

    /** Clientes com mensagem sem resposta, fora do assistente. */
    long waitingCustomers(UUID companyId, LocalDateTime now);

    /** Oportunidades abertas sem mudança desde {@code since}. */
    long stalledDeals(UUID companyId, LocalDateTime since);

    boolean conversationExists(UUID companyId, UUID conversationId);
}
