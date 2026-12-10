package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.sales.pipeline.application.dto.AddItemRequest;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityItem;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.dto.UpdateItemRequest;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityDetailsRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityDetailsRepository.CatalogPrice;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityRepository;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository;
import com.becommerce.crm.sales.pipeline.domain.Opportunity;
import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpportunityDetailsServiceTest {

    private final UUID company = UUID.randomUUID();
    private final UUID contact = UUID.randomUUID();
    private final OpportunityUseCase opportunities = mock(OpportunityUseCase.class);
    private final OpportunityDetailsRepository details = mock(OpportunityDetailsRepository.class);
    private final OpportunityRepository repository = mock(OpportunityRepository.class);
    private final OpportunityEventRepository events = mock(OpportunityEventRepository.class);
    private final OpportunityDetailsService service = new OpportunityDetailsService(opportunities, details,
            repository, mock(PipelineBoardRepository.class), events);
    private final Opportunity deal = Opportunity.create(company, "Negócio", new BigDecimal("50"), contact,
            UUID.randomUUID(), UUID.randomUUID(), null, null, null);
    private final UUID catalog = UUID.randomUUID();

    @BeforeEach
    void data() {
        when(repository.findById(deal.getId())).thenReturn(Optional.of(deal));
        when(details.catalogItem(company, catalog)).thenReturn(Optional.of(new CatalogPrice("Limpeza",
                new BigDecimal("120.50"))));
    }

    private static OpportunityItem item(String quantity, String price) {
        return new OpportunityItem(UUID.randomUUID(), null, "Limpeza", new BigDecimal(quantity),
                new BigDecimal(price));
    }

    @Test
    void incluir_usaOPrecoDoCatalogo_eSomaOsProdutosNoValor() {
        when(details.items(company, deal.getId())).thenReturn(List.of())
                .thenReturn(List.of(item("2", "120.50"), item("1.5", "10.01")));
        service.addItem(company, deal.getId(), new AddItemRequest(catalog, new BigDecimal("2"), null), null);

        verify(details).addItem(eq(company), eq(deal.getId()), argThat(i -> "Limpeza".equals(i.name())
                && i.unitPrice().compareTo(new BigDecimal("120.50")) == 0));
        assertEquals(new BigDecimal("256.02"), deal.getValue());
        verify(events).add(eq(company), eq(deal.getId()), any(), argThat(e -> e.type() == OpportunityEventType.ITEM
                && "2 × Limpeza a R$ 120,50".equals(e.to())));
        verify(events).add(eq(company), eq(deal.getId()), any(), argThat(e -> e.type() == OpportunityEventType.VALUE
                && "256.02".equals(e.to())));
    }

    @Test
    void produtoSemPreco_exigeInformar() {
        when(details.catalogItem(company, catalog)).thenReturn(Optional.of(new CatalogPrice("Avaliação", null)));
        assertThrows(PipelineValidationException.class, () -> service.addItem(company, deal.getId(),
                new AddItemRequest(catalog, BigDecimal.ONE, null), null));
        verify(details, never()).addItem(any(), any(), any());
    }

    @Test
    void removerOUltimo_mantemOValor_eRemoverDeNovoDaConflito() {
        OpportunityItem only = item("1", "50");
        when(details.items(company, deal.getId())).thenReturn(List.of(only)).thenReturn(List.of());
        service.removeItem(company, deal.getId(), only.id(), null);
        assertEquals(new BigDecimal("50.00"), deal.getValue());
        verify(repository, never()).save(any());
        assertThrows(PipelineConflictException.class,
                () -> service.removeItem(company, deal.getId(), only.id(), null));
    }

    @Test
    void oportunidadeConcluida_naoMudaProdutos() {
        deal.markWon(LocalDateTime.now());
        assertThrows(PipelineValidationException.class, () -> service.updateItem(company, deal.getId(),
                UUID.randomUUID(), new UpdateItemRequest(BigDecimal.ONE, BigDecimal.TEN), null));
    }

    @Test
    void conversaSoVaiParaQuemPodeVerOAtendimento() {
        UUID conversation = UUID.randomUUID();
        OpportunityResponse response = mock(OpportunityResponse.class);
        when(response.contactId()).thenReturn(contact);
        when(opportunities.getById(company, deal.getId())).thenReturn(response);
        when(details.lastConversation(company, contact)).thenReturn(Optional.of(conversation));
        assertNull(service.details(company, deal.getId(), false).conversationId());
        assertEquals(conversation, service.details(company, deal.getId(), true).conversationId());
    }
}
