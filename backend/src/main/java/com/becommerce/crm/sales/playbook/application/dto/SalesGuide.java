package com.becommerce.crm.sales.playbook.application.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** O que o manual diz para a oportunidade agora: só a etapa atual e as ofertas que valem hoje. */
public record SalesGuide(String stageName, boolean open, List<Step> steps, List<PlaybookItem> items) {

    public record Step(UUID id, String text, boolean required, boolean done, String doneBy, LocalDateTime doneAt) {
    }
}
