package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.QueueResponse;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelQueueUseCase;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelQueueRepository;
import com.becommerce.crm.communication.omnichannel.domain.InboxQueue;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelQueueConflictException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class OmnichannelQueueService implements OmnichannelQueueUseCase {

    private final OmnichannelQueueRepository queueRepository;

    public OmnichannelQueueService(OmnichannelQueueRepository queueRepository) {
        this.queueRepository = queueRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<QueueResponse> list(UUID companyId) {
        return inTenant(companyId, () -> queueRepository.listWithOpenCounts(companyId));
    }

    @Override
    @Transactional
    public QueueResponse create(UUID companyId, String name) {
        return inTenant(companyId, () -> {
            String clean = name.trim();
            if (queueRepository.existsByName(companyId, clean, null)) {
                throw new OmnichannelQueueConflictException(clean);
            }
            InboxQueue queue = queueRepository.insert(companyId, clean);
            return new QueueResponse(queue.id(), queue.name(), 0);
        });
    }

    @Override
    @Transactional
    public QueueResponse rename(UUID companyId, UUID queueId, String name) {
        return inTenant(companyId, () -> {
            requireQueue(companyId, queueId);
            String clean = name.trim();
            if (queueRepository.existsByName(companyId, clean, queueId)) {
                throw new OmnichannelQueueConflictException(clean);
            }
            queueRepository.rename(companyId, queueId, clean);
            return queueRepository.listWithOpenCounts(companyId).stream()
                    .filter(q -> q.id().equals(queueId)).findFirst()
                    .orElse(new QueueResponse(queueId, clean, 0));
        });
    }

    @Override
    @Transactional
    public void delete(UUID companyId, UUID queueId) {
        inTenant(companyId, () -> {
            requireQueue(companyId, queueId);
            queueRepository.delete(companyId, queueId);
            return null;
        });
    }

    private InboxQueue requireQueue(UUID companyId, UUID queueId) {
        return queueRepository.findById(companyId, queueId)
                .orElseThrow(() -> new OmnichannelNotFoundException(queueId, "Setor"));
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
