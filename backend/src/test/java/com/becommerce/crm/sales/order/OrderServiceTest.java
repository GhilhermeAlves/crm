package com.becommerce.crm.sales.order;

import com.becommerce.crm.sales.order.application.OrderRequest;
import com.becommerce.crm.sales.order.application.OrderService;
import com.becommerce.crm.sales.order.application.OrderView;
import com.becommerce.crm.sales.order.domain.OrderValidationException;
import com.becommerce.crm.sales.order.infrastructure.OrderRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderServiceTest {

    private final OrderRepository repo = mock(OrderRepository.class);
    private final OrderService service = new OrderService(repo);
    private final UUID company = UUID.randomUUID();

    private static OrderRequest request(String fulfillment, String address) {
        return new OrderRequest(null, "Maria", "11999990000", fulfillment, address, "PIX", false,
                new BigDecimal("7.5"), null,
                List.of(new OrderRequest.Item(null, "Camiseta", new BigDecimal("2"), new BigDecimal("49.90")),
                        new OrderRequest.Item(null, "Boné", BigDecimal.ONE, new BigDecimal("39.90"))));
    }

    private static OrderView view(UUID id, String status) {
        return new OrderView(id, 1, null, "Maria", null, "PICKUP", null, null, false, status, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, null, null, LocalDateTime.now(), LocalDateTime.now(),
                new ArrayList<>());
    }

    @Test
    void createSumsItemsAndFeeWithNextNumber() {
        UUID id = UUID.randomUUID();
        when(repo.nextNumber(company)).thenReturn(7);
        when(repo.insert(eq(company), eq(7), any(), eq("DELIVERY"), any(), any(), any())).thenReturn(id);
        when(repo.find(company, id)).thenReturn(Optional.of(view(id, "NEW")));

        service.create(company, request("delivery", "Rua A, 10"), null);

        verify(repo).insert(eq(company), eq(7), any(), eq("DELIVERY"), eq(new BigDecimal("139.70")),
                eq(new BigDecimal("7.50")), any());
    }

    @Test
    void pickupIgnoresFeeAndAddress() {
        UUID id = UUID.randomUUID();
        when(repo.insert(any(), any(Integer.class), any(), eq("PICKUP"), any(), any(), any())).thenReturn(id);
        when(repo.find(company, id)).thenReturn(Optional.of(view(id, "NEW")));

        service.create(company, request("PICKUP", null), null);

        verify(repo).insert(eq(company), eq(0), any(), eq("PICKUP"), eq(new BigDecimal("139.70")),
                eq(new BigDecimal("0.00")), any());
    }

    @Test
    void deliveryNeedsAddress() {
        assertThatThrownBy(() -> service.create(company, request("DELIVERY", " "), null))
                .isInstanceOf(OrderValidationException.class);
        verify(repo, never()).nextNumber(any());
    }

    @Test
    void cancelledOrderDoesNotMove() {
        UUID id = UUID.randomUUID();
        when(repo.find(company, id)).thenReturn(Optional.of(view(id, "CANCELLED")));
        assertThatThrownBy(() -> service.changeStatus(company, id, "CONFIRMED", null))
                .isInstanceOf(OrderValidationException.class);
    }

    @Test
    void cancelKeepsReason() {
        UUID id = UUID.randomUUID();
        when(repo.find(company, id)).thenReturn(Optional.of(view(id, "NEW")));
        service.changeStatus(company, id, "cancelled", "  cliente desistiu ");
        verify(repo).updateStatus(company, id, "CANCELLED", "cliente desistiu");
    }

    @Test
    void rejectsUnknownStatus() {
        assertThatThrownBy(() -> service.changeStatus(company, UUID.randomUUID(), "XYZ", null))
                .isInstanceOf(OrderValidationException.class);
        assertThat(OrderService.class).isNotNull();
    }
}
