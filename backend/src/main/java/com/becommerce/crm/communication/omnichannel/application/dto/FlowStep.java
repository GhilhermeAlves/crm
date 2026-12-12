package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.UUID;

/**
 * Um passo do fluxo. Só os campos do tipo valem: MESSAGE usa {@code text}, WAIT usa
 * {@code minutes}, QUEUE usa {@code queueId} (nulo = Geral), ASSIGN usa {@code userId}.
 */
public record FlowStep(Type type, String text, Integer minutes, UUID queueId, UUID userId) {

    public enum Type { MESSAGE, WAIT, QUEUE, ASSIGN, RETURN_TO_AI, RESOLVE }

    static final int MAX_TEXT = 4000;
    /** Até 30 dias de espera num passo. */
    static final int MAX_MINUTES = 30 * 24 * 60;

    /** Mensagem de erro em português, ou {@code null} se o passo estiver certo. */
    public String problem() {
        if (type == null) {
            return "Escolha o tipo de cada passo.";
        }
        return switch (type) {
            case MESSAGE -> text == null || text.isBlank() ? "Escreva a mensagem do passo."
                    : text.length() > MAX_TEXT ? "A mensagem pode ter até " + MAX_TEXT + " caracteres." : null;
            case WAIT -> minutes == null || minutes < 1 || minutes > MAX_MINUTES
                    ? "A espera vai de 1 minuto a 30 dias." : null;
            case ASSIGN -> userId == null ? "Escolha o responsável do passo." : null;
            default -> null;
        };
    }

    /** Só os campos do tipo, para não guardar sobra de outro tipo. */
    public FlowStep clean() {
        return switch (type) {
            case MESSAGE -> new FlowStep(type, text.strip(), null, null, null);
            case WAIT -> new FlowStep(type, null, minutes, null, null);
            case QUEUE -> new FlowStep(type, null, null, queueId, null);
            case ASSIGN -> new FlowStep(type, null, null, null, userId);
            default -> new FlowStep(type, null, null, null, null);
        };
    }
}
