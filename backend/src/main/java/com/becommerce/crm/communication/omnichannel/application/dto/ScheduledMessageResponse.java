package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.SendSchedule;

import java.time.LocalDateTime;
import java.util.UUID;

/** {@code failed}: não saiu e não será tentada de novo; {@code lastError} diz por quê. */
public record ScheduledMessageResponse(UUID id, String body, SendSchedule.Recurrence recurrence,
                                       SendSchedule.HolidayRule holidayRule, LocalDateTime nextRunAt,
                                       boolean failed, String lastError, String createdByName) {
}
