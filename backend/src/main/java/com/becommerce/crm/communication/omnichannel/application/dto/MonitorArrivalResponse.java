package com.becommerce.crm.communication.omnichannel.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** Protocolo aberto hoje. */
public record MonitorArrivalResponse(UUID conversationId, long number, LocalDateTime openedAt, String contactName,
                                     String externalPhone, String channelName, String queueName,
                                     String assigneeName, LocalDateTime firstRespondedAt, LocalDateTime closedAt) {
}
