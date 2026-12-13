package com.becommerce.crm.automation.ai.domain;

import java.util.List;

/** Tentativa de ligar um agente com bloqueadores pendentes. Vira HTTP 422 com a lista. */
public class AiAgentNotReadyException extends RuntimeException {

    private final List<String> blockers;

    public AiAgentNotReadyException(List<String> blockers) {
        super("Antes de ligar, resolva: " + String.join(", ", blockers));
        this.blockers = List.copyOf(blockers);
    }

    public List<String> getBlockers() {
        return blockers;
    }
}
