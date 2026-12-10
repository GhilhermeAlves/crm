package com.becommerce.crm.sales.scheduling.application.dto;

import java.util.List;

/**
 * {@code configured}: dá para marcar horários, ou a agenda já está em uso (tem compromissos).
 * {@code missing} diz o que falta para oferecer horários, na ordem do assistente.
 */
public record AgendaStatusResponse(boolean configured, List<Missing> missing) {

    public enum Missing {
        PROFESSIONALS, TYPES, HOURS
    }
}
