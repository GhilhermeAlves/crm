package com.becommerce.crm.automation.ai.application.agent;

import java.util.regex.Pattern;

/**
 * Marcas de controle que o agente coloca no fim da resposta (Fase 3). O runtime
 * as remove antes de enviar ao cliente e age sobre elas: registrar a pergunta
 * sem resposta ou passar a conversa ao próximo agente do encadeamento.
 */
public final class AgentMarkers {

    public static final String UNANSWERED = "[[SEM_RESPOSTA]]";
    public static final String HANDOFF = "[[PROXIMO_AGENTE]]";

    private static final Pattern ANY = Pattern.compile("\\s*\\[\\[(SEM_RESPOSTA|PROXIMO_AGENTE)]]\\s*");

    private AgentMarkers() {
    }

    public record Parsed(String text, boolean unanswered, boolean handoff) {
    }

    public static Parsed parse(String reply) {
        if (reply == null) {
            return new Parsed(null, false, false);
        }
        boolean unanswered = reply.contains(UNANSWERED);
        boolean handoff = reply.contains(HANDOFF);
        String text = ANY.matcher(reply).replaceAll(" ").strip();
        return new Parsed(text, unanswered, handoff);
    }
}
