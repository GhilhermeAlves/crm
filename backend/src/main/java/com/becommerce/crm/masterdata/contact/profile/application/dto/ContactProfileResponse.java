package com.becommerce.crm.masterdata.contact.profile.application.dto;

import com.becommerce.crm.masterdata.contact.profile.domain.MessagingConsent;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Ficha de relacionamento. {@code phones} são os números conhecidos do cliente (cadastro e
 * conversas); {@code conversationId} é a conversa mais recente, nula se não houver.
 */
public record ContactProfileResponse(MessagingConsent consent, UUID defaultQueueId, String defaultQueueName,
                                     UUID defaultAssigneeId, String defaultAssigneeName, String preferredPhone,
                                     List<String> phones, List<ContactTagResponse> tags,
                                     List<ConsentEventResponse> consentHistory, UUID conversationId,
                                     long tickets, long closedTickets, BigDecimal wonValue,
                                     String companyName, String jobTitle) {
}
