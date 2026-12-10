package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.QueueResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelQueueRepository;
import com.becommerce.crm.communication.omnichannel.domain.InboxQueue;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelQueueConflictException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OmnichannelQueueServiceTest {

    private final UUID companyId = UUID.randomUUID();

    @Mock OmnichannelQueueRepository queueRepository;
    @InjectMocks OmnichannelQueueService service;

    @Test
    void create_shouldTrimAndInsert() {
        UUID id = UUID.randomUUID();
        when(queueRepository.existsByName(companyId, "Comercial", null)).thenReturn(false);
        when(queueRepository.insert(companyId, "Comercial"))
                .thenReturn(new InboxQueue(id, companyId, "Comercial", LocalDateTime.now()));

        QueueResponse response = service.create(companyId, "  Comercial ");

        assertEquals(id, response.id());
        assertEquals("Comercial", response.name());
    }

    @Test
    void create_withDuplicateName_shouldConflict() {
        when(queueRepository.existsByName(eq(companyId), eq("Comercial"), isNull())).thenReturn(true);

        assertThrows(OmnichannelQueueConflictException.class, () -> service.create(companyId, "Comercial"));
        verify(queueRepository, never()).insert(any(), any());
    }

    @Test
    void rename_shouldCheckOtherQueuesWithSameName() {
        UUID id = UUID.randomUUID();
        when(queueRepository.findById(companyId, id))
                .thenReturn(Optional.of(new InboxQueue(id, companyId, "Velho", LocalDateTime.now())));
        when(queueRepository.existsByName(companyId, "Novo", id)).thenReturn(false);
        when(queueRepository.listWithOpenCounts(companyId)).thenReturn(List.of(new QueueResponse(id, "Novo", 3)));

        QueueResponse response = service.rename(companyId, id, "Novo");

        verify(queueRepository).rename(companyId, id, "Novo");
        assertEquals(3, response.openConversations());
    }

    @Test
    void delete_unknownQueue_shouldThrowNotFound() {
        UUID id = UUID.randomUUID();
        when(queueRepository.findById(companyId, id)).thenReturn(Optional.empty());

        assertThrows(OmnichannelNotFoundException.class, () -> service.delete(companyId, id));
        verify(queueRepository, never()).delete(any(), any());
    }

    @Test
    void delete_shouldRemoveQueue() {
        UUID id = UUID.randomUUID();
        when(queueRepository.findById(companyId, id))
                .thenReturn(Optional.of(new InboxQueue(id, companyId, "Geral 2", LocalDateTime.now())));

        service.delete(companyId, id);

        verify(queueRepository).delete(companyId, id);
    }
}
