package com.becommerce.crm.sales.pipeline.application.dto;

import java.time.LocalDate;
import java.util.UUID;

/** Filtros do quadro. O período é o da criação da oportunidade. */
public record BoardFilter(String text, UUID assignedTo, boolean unassigned, boolean stale,
                          LocalDate from, LocalDate to, BoardSort sort) {
}
