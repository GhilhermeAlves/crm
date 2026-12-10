package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.BulkAction;
import com.becommerce.crm.communication.omnichannel.application.dto.BulkRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.BulkResult;
import com.becommerce.crm.communication.omnichannel.application.dto.ResolveRequest;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

/**
 * Aplica a mesma ação a várias conversas. Cada uma tem a própria transação: a que
 * falhar não desfaz as outras e volta na lista de falhas.
 */
@Service
public class InboxBulkService {

    private static final Logger log = LoggerFactory.getLogger(InboxBulkService.class);

    private final OmnichannelInboxUseCase inbox;

    public InboxBulkService(OmnichannelInboxUseCase inbox) {
        this.inbox = inbox;
    }

    public BulkResult run(UUID companyId, BulkRequest request, Actor actor) {
        if (request.action() == BulkAction.ASSIGN && request.userId() == null) {
            throw new OmnichannelValidationException("Escolha para quem encaminhar.");
        }
        List<UUID> succeeded = new ArrayList<>();
        List<BulkResult.Failure> failed = new ArrayList<>();
        for (UUID id : new LinkedHashSet<>(request.conversationIds())) {
            try {
                apply(companyId, id, request, actor);
                succeeded.add(id);
            } catch (OmnichannelNotFoundException e) {
                failed.add(new BulkResult.Failure(id, e.getMessage()));
            } catch (RuntimeException e) {
                log.warn("Ação em massa {} falhou (company={}, conversation={}): {}",
                        request.action(), companyId, id, e.getMessage());
                failed.add(new BulkResult.Failure(id, "Não foi possível atualizar a conversa."));
            }
        }
        return new BulkResult(succeeded, failed);
    }

    private void apply(UUID companyId, UUID id, BulkRequest r, Actor actor) {
        switch (r.action()) {
            case ASSIGN -> inbox.assign(companyId, id, r.userId(), actor);
            case UNASSIGN -> inbox.unassign(companyId, id, actor);
            case PENDING -> inbox.setPending(companyId, id, actor);
            case SECTOR -> inbox.moveToQueue(companyId, id, r.queueId(), actor);
            case READ -> inbox.markRead(companyId, id);
            case UNREAD -> inbox.markUnread(companyId, id, actor);
            case RESOLVE -> inbox.resolve(companyId, id, new ResolveRequest(r.closeReasonId(), null), actor);
        }
    }
}
