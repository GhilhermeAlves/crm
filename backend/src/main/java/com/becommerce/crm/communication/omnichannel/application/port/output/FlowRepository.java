package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.FlowResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Fluxos da empresa e as execuções deles nas conversas (RLS por empresa). */
public interface FlowRepository {

    List<FlowResponse> list(UUID companyId);

    Optional<FlowResponse> find(UUID companyId, UUID id);

    void insert(UUID companyId, FlowResponse flow);

    boolean update(UUID companyId, FlowResponse flow);

    boolean delete(UUID companyId, UUID id);

    enum RunStatus { RUNNING, DONE, CANCELED, FAILED }

    record Run(UUID id, UUID conversationId, String flowName, List<FlowStep> steps, boolean stopOnReply,
               int stepIndex, LocalDateTime nextRunAt, RunStatus status, UUID startedBy, String startedByName,
               LocalDateTime createdAt) {
    }

    /** Falso se a conversa já tem um fluxo rodando. */
    boolean insertRun(UUID companyId, UUID flowId, Run run);

    Optional<Run> findRun(UUID companyId, UUID id);

    Optional<Run> findRunning(UUID companyId, UUID conversationId);

    /** Pega a execução para rodar agora; falso se outro processo pegou antes ou ela mudou. */
    boolean claim(UUID companyId, UUID id, int stepIndex, LocalDateTime now);

    /** Próximo passo e quando roda. */
    void advance(UUID companyId, UUID id, int stepIndex, LocalDateTime nextRunAt);

    /** Encerra (só se ainda estiver rodando); falso se já tinha terminado. */
    boolean finish(UUID companyId, UUID id, RunStatus status, String error, LocalDateTime now);

    /** Variáveis da execução ({@code {{variavel.*}}}); vazio se não houver. */
    default java.util.Map<String, Object> variables(UUID companyId, UUID runId) {
        return java.util.Map.of();
    }

    /** Junta variáveis às da execução (a chave nova substitui a antiga). */
    default void mergeVariables(UUID companyId, UUID runId, java.util.Map<String, Object> variables) {
    }

    /**
     * A execução mais recente desde que o protocolo atual foi aberto (ou de sempre, se a
     * conversa não tem protocolo aberto). Vazio = o fluxo do canal ainda não rodou nele.
     */
    default Optional<Run> lastRunInCurrentTicket(UUID companyId, UUID conversationId) {
        return Optional.empty();
    }
}
