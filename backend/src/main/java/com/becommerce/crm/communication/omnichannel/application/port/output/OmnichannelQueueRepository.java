package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.QueueResponse;
import com.becommerce.crm.communication.omnichannel.domain.InboxQueue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Filas do Inbox (RLS por empresa). */
public interface OmnichannelQueueRepository {

    List<QueueResponse> listWithOpenCounts(UUID companyId);

    Optional<InboxQueue> findById(UUID companyId, UUID id);

    boolean existsByName(UUID companyId, String name, UUID exceptId);

    InboxQueue insert(UUID companyId, String name);

    void rename(UUID companyId, UUID id, String name);

    void delete(UUID companyId, UUID id);
}
