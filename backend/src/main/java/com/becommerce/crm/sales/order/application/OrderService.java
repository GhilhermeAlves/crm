package com.becommerce.crm.sales.order.application;

import com.becommerce.crm.sales.order.domain.OrderNotFoundException;
import com.becommerce.crm.sales.order.domain.OrderStatus;
import com.becommerce.crm.sales.order.domain.OrderValidationException;
import com.becommerce.crm.sales.order.infrastructure.OrderRepository;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Pedidos: lançar, avançar de etapa, cancelar e marcar como pago. */
@Service
public class OrderService {

    static final int LIST_LIMIT = 500;

    private final OrderRepository orders;

    public OrderService(OrderRepository orders) {
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public List<OrderView> list(UUID companyId) {
        return inTenant(companyId, () -> orders.findAll(companyId, LIST_LIMIT));
    }

    @Transactional
    public OrderView create(UUID companyId, OrderRequest request, UUID userId) {
        String fulfillment = request.fulfillment().trim().toUpperCase();
        if (!fulfillment.equals("DELIVERY") && !fulfillment.equals("PICKUP")) {
            throw new OrderValidationException("Escolha entrega ou retirada.");
        }
        if (fulfillment.equals("DELIVERY") && (request.address() == null || request.address().isBlank())) {
            throw new OrderValidationException("Informe o endereço de entrega.");
        }
        BigDecimal subtotal = subtotal(request.items());
        BigDecimal fee = fulfillment.equals("DELIVERY") && request.deliveryFee() != null
                ? request.deliveryFee().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
        return inTenant(companyId, () -> {
            int number = orders.nextNumber(companyId);
            UUID id = orders.insert(companyId, number, request, fulfillment, subtotal, fee, userId);
            return orders.find(companyId, id).orElseThrow(OrderNotFoundException::new);
        });
    }

    @Transactional
    public OrderView changeStatus(UUID companyId, UUID orderId, String status, String reason) {
        OrderStatus target = parse(status);
        return inTenant(companyId, () -> {
            OrderView order = orders.find(companyId, orderId).orElseThrow(OrderNotFoundException::new);
            OrderStatus current = OrderStatus.valueOf(order.status());
            if (current == OrderStatus.CANCELLED) {
                throw new OrderValidationException("Este pedido foi cancelado e não muda mais de etapa.");
            }
            if (target == OrderStatus.CANCELLED && current == OrderStatus.DELIVERED) {
                throw new OrderValidationException("Um pedido entregue não pode ser cancelado.");
            }
            String cleanReason = target == OrderStatus.CANCELLED && reason != null && !reason.isBlank()
                    ? reason.trim().substring(0, Math.min(reason.trim().length(), 300)) : null;
            orders.updateStatus(companyId, orderId, target.name(), cleanReason);
            return orders.find(companyId, orderId).orElseThrow(OrderNotFoundException::new);
        });
    }

    @Transactional
    public OrderView setPaid(UUID companyId, UUID orderId, boolean paid) {
        return inTenant(companyId, () -> {
            orders.find(companyId, orderId).orElseThrow(OrderNotFoundException::new);
            orders.updatePaid(companyId, orderId, paid);
            return orders.find(companyId, orderId).orElseThrow(OrderNotFoundException::new);
        });
    }

    static BigDecimal subtotal(List<OrderRequest.Item> items) {
        return items.stream().map(i -> i.unitPrice().multiply(i.quantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
    }

    private static OrderStatus parse(String status) {
        try {
            return OrderStatus.valueOf(status == null ? "" : status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new OrderValidationException("Etapa do pedido inválida.");
        }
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
