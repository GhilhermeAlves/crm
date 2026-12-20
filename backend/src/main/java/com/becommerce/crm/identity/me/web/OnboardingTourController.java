package com.becommerce.crm.identity.me.web;

import com.becommerce.crm.identity.me.application.service.OnboardingTourService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tour de boas-vindas do próprio usuário (V218). */
@RestController
@RequestMapping("/api/v1/me/tour")
public class OnboardingTourController {

    private final OnboardingTourService service;

    public OnboardingTourController(OnboardingTourService service) {
        this.service = service;
    }

    public record TourState(boolean completed) {}

    public record FinishRequest(boolean skipped) {}

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TourState> state(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(new TourState(service.isCompleted(principal.userId())));
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TourState> finish(@RequestBody(required = false) FinishRequest request,
                                            @AuthenticationPrincipal CurrentUser principal) {
        service.finish(principal.userId(), request != null && request.skipped());
        return ResponseEntity.ok(new TourState(true));
    }
}
