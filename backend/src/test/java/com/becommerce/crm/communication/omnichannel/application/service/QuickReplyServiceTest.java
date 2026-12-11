package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.QuickReplyRequest;
import com.becommerce.crm.communication.omnichannel.application.port.output.QuickReplyRepository;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class QuickReplyServiceTest {

    private final QuickReplyRepository replies = mock(QuickReplyRepository.class);
    private final QuickReplyService service = new QuickReplyService(replies);
    private final UUID companyId = UUID.randomUUID();

    @Test
    void atalho_perdeABarraEFicaMinusculo() {
        var saved = service.create(companyId, new QuickReplyRequest(" /Endereço ", " Olá {{nome}} "));
        assertEquals("endereço", saved.shortcut());
        assertEquals("Olá {{nome}}", saved.body());
    }

    @Test
    void atalhoComEspacoOuLongo_eRecusado() {
        for (String invalid : new String[] {"bom dia", "/", "a/b", "a".repeat(31)}) {
            assertThrows(OmnichannelValidationException.class,
                    () -> service.create(companyId, new QuickReplyRequest(invalid, "x")), invalid);
        }
        verifyNoInteractions(replies);
    }

    @Test
    void repetidoEInexistente_avisam() {
        doThrow(new DuplicateKeyException("uq")).when(replies).add(any(), any());
        var request = new QuickReplyRequest("pix", "x");
        assertEquals("Já existe o atalho /pix.", assertThrows(OmnichannelConflictException.class,
                () -> service.create(companyId, request)).getMessage());

        UUID missing = UUID.randomUUID();
        assertThrows(OmnichannelNotFoundException.class, () -> service.update(companyId, missing, request));
        assertThrows(OmnichannelNotFoundException.class, () -> service.delete(companyId, missing));
    }
}
