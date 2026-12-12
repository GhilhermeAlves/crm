package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.communication.omnichannel.application.service.ConversationContactResolver;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.out.StageRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpportunityImportServiceTest {

    private final OpportunityUseCase opportunities = mock(OpportunityUseCase.class);
    private final ConversationContactResolver contacts = mock(ConversationContactResolver.class);
    private final StageRepository stages = mock(StageRepository.class);
    private final OpportunityImportService service = new OpportunityImportService(opportunities, contacts, stages);
    private final UUID company = UUID.randomUUID();
    private final UUID pipeline = UUID.randomUUID();

    @Test
    void valor_aceitaFormatoBrasileiro_eVazio() {
        assertEquals(new BigDecimal("1234.50"), OpportunityImportService.value("R$ 1.234,50"));
        assertNull(OpportunityImportService.value(""));
    }

    @Test
    void linhaSemNomeNemTelefone_viraErro_eAsOutrasSeguem() {
        UUID contact = UUID.randomUUID();
        when(stages.findByPipelineIdOrdered(pipeline)).thenReturn(List.of());
        when(contacts.findByPhone(company, "11999998888")).thenReturn(null);
        when(contacts.create(eq(company), eq("Ana"), eq("11999998888"), eq(ChannelType.WHATSAPP)))
                .thenReturn(contact);
        OpportunityResponse created = mock(OpportunityResponse.class);
        when(opportunities.create(eq(company), eq(pipeline), any(), any())).thenReturn(created);

        var result = service.run(company, pipeline,
                "Título,Nome,Telefone,Valor\nImplante,Ana,11999998888,\n,,,10\n", null);

        assertEquals(1, result.created());
        assertEquals(1, result.errors().size());
        assertTrue(result.errors().get(0).startsWith("Linha 3"));
        verify(contacts).create(eq(company), anyString(), eq("11999998888"), eq(ChannelType.WHATSAPP));
    }
}
