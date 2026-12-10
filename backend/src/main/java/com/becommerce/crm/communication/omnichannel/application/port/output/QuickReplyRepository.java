package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.QuickReplyResponse;

import java.util.List;
import java.util.UUID;

/** Atalho repetido lança {@link org.springframework.dao.DuplicateKeyException}. */
public interface QuickReplyRepository {

    List<QuickReplyResponse> findAll(UUID companyId);

    void add(UUID companyId, QuickReplyResponse reply);

    /** {@code false} quando não existe. */
    boolean update(UUID companyId, QuickReplyResponse reply);

    /** {@code false} quando não existe. */
    boolean delete(UUID companyId, UUID id);
}
