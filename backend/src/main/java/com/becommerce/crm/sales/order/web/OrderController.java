package com.becommerce.crm.sales.order.web;

import com.becommerce.crm.sales.order.application.OrderRequest;
import com.becommerce.crm.sales.order.application.OrderService;
import com.becommerce.crm.sales.order.application.OrderView;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Tela Pedidos. Quem vê o pipeline vê os pedidos; quem atualiza oportunidades lança e move. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/orders")
public class OrderController {

    private static final String DENIED = "Você só pode acessar os pedidos da sua própria empresa.";

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    public record StatusRequest(String status, String reason) {
    }

    public record PaidRequest(boolean paid) {
    }

    @GetMapping
    @PreAuthorize("hasAuthority('opportunity:read')")
    public List<OrderView> list(@CurrentCompanyId(DENIED) UUID companyId) {
        return service.list(companyId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('opportunity:update')")
    public OrderView create(@CurrentCompanyId(DENIED) UUID companyId, @Valid @RequestBody OrderRequest request,
                            @AuthenticationPrincipal CurrentUser principal) {
        return service.create(companyId, request, principal.userId());
    }

    @PutMapping("/{orderId}/status")
    @PreAuthorize("hasAuthority('opportunity:update')")
    public OrderView status(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID orderId,
                            @RequestBody StatusRequest request) {
        return service.changeStatus(companyId, orderId, request.status(), request.reason());
    }

    @PutMapping("/{orderId}/paid")
    @PreAuthorize("hasAuthority('opportunity:update')")
    public OrderView paid(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID orderId,
                          @RequestBody PaidRequest request) {
        return service.setPaid(companyId, orderId, request.paid());
    }
}
