package com.becommerce.auth.presentation.rest;

import com.becommerce.auth.application.gateway.port.input.GatewayOidcUseCase;
import com.becommerce.auth.application.gateway.port.input.IdentityProviderCatalog;
import com.becommerce.auth.domain.gateway.GatewaySession;
import com.becommerce.auth.domain.gateway.OidcGatewayException;
import com.becommerce.auth.domain.identity.exception.CrmAccessDeniedException;
import com.becommerce.auth.infrastructure.config.SecurityConfig;
import com.becommerce.auth.infrastructure.gateway.ForwardedOriginResolver;
import com.becommerce.auth.infrastructure.gateway.GatewayCookieFactory;
import com.becommerce.auth.infrastructure.gateway.OidcGatewayProperties;
import com.becommerce.auth.infrastructure.security.JwtAuthenticationEntryPoint;
import com.becommerce.auth.infrastructure.security.KeycloakIdentityConverter;
import com.becommerce.auth.presentation.rest.handler.GlobalExceptionHandler;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OidcGatewayController.class)
@Import({SecurityConfig.class, KeycloakIdentityConverter.class, JwtAuthenticationEntryPoint.class,
        GlobalExceptionHandler.class})
@ActiveProfiles("test")
class OidcGatewayControllerTest {

    private static final String AUTH_URI = "https://srv1348261.hstgr.cloud/realms/CRM/protocol/openid-connect/auth?response_type=code";
    private static final String END_SESSION_URI = "https://srv1348261.hstgr.cloud/realms/CRM/protocol/openid-connect/logout";
    private static final UUID USER_ID = UUID.fromString("974bbedb-298d-4ec6-a037-514b24c248e4");
    private static final UUID COMPANY_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Autowired private MockMvc mockMvc;

    @MockBean private JwtDecoder jwtDecoder;
    @MockBean private GatewayOidcUseCase gatewayOidcUseCase;
    @MockBean private GatewayCookieFactory cookieFactory;
    @MockBean private IdentityProviderCatalog identityProviderCatalog;
    @MockBean private OidcGatewayProperties properties;
    @MockBean private ForwardedOriginResolver forwardedOriginResolver;

    private GatewaySession session() {
        Instant now = Instant.now();
        return new GatewaySession("opaque-session-token", USER_ID, "a@b.com", COMPANY_ID, COMPANY_ID,
                List.of("AGENT"), List.of(), "sub", "sid", "keycloak", "Ghilherme",
                now, now.plusSeconds(3600), now, "id-token-hint", "access", "refresh",
                now.plusSeconds(300), "csrf-token", null);
    }

    private Cookie sessionCookie() {
        return new Cookie("crm_session", "opaque-session-token");
    }

    private void stubCookies() {
        when(cookieFactory.createSessionCookie(anyString(), any()))
                .thenReturn(ResponseCookie.from("crm_session", "opaque").build());
        when(cookieFactory.createCsrfCookie(anyString(), any()))
                .thenReturn(ResponseCookie.from("XSRF-TOKEN", "csrf").build());
    }

    @Test
    void shouldRedirectToKeycloakAuthorizationEndpoint() throws Exception {
        when(gatewayOidcUseCase.beginAuthorization(eq("/dashboard"), nullable(String.class), nullable(String.class)))
                .thenReturn(new GatewayOidcUseCase.BeginAuthorization(AUTH_URI, "/dashboard"));

        mockMvc.perform(get("/auth/authorize").param("redirect", "/dashboard"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(AUTH_URI));
    }

    @Test
    void shouldForwardProviderSelectionToTheGateway() throws Exception {
        when(gatewayOidcUseCase.beginAuthorization(eq("/dashboard"), eq("google"), nullable(String.class)))
                .thenReturn(new GatewayOidcUseCase.BeginAuthorization(AUTH_URI + "&kc_idp_hint=google", "/dashboard"));

        mockMvc.perform(get("/auth/authorize").param("redirect", "/dashboard").param("provider", "google"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(AUTH_URI + "&kc_idp_hint=google"));
    }

    @Test
    void shouldExposeThePublicIdentityProviderCatalog() throws Exception {
        when(identityProviderCatalog.list()).thenReturn(List.of(
                new IdentityProviderCatalog.IdentityProviderInfo("google", "Google", true),
                new IdentityProviderCatalog.IdentityProviderInfo("apple", "Apple", false)));

        mockMvc.perform(get("/auth/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alias").value("google"))
                .andExpect(jsonPath("$[0].label").value("Google"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].alias").value("apple"))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void shouldRejectOpenRedirectWith400() throws Exception {
        when(gatewayOidcUseCase.beginAuthorization(eq("//evil.example"), nullable(String.class), nullable(String.class)))
                .thenThrow(new OidcGatewayException("OPEN_REDIRECT", 400, "Redirect não permitido pela allowlist."));

        mockMvc.perform(get("/auth/authorize").param("redirect", "//evil.example"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OPEN_REDIRECT"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shouldRejectDisabledProviderWith400ThroughAuthorize() throws Exception {
        when(gatewayOidcUseCase.beginAuthorization(eq("/dashboard"), eq("microsoft"), nullable(String.class)))
                .thenThrow(new OidcGatewayException("PROVIDER_NOT_AVAILABLE", 400,
                        "Provider de identidade não está disponível."));

        mockMvc.perform(get("/auth/authorize").param("redirect", "/dashboard").param("provider", "microsoft"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROVIDER_NOT_AVAILABLE"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shouldSetSessionAndCsrfCookieAndRedirectAfterSuccessfulLogin() throws Exception {
        when(gatewayOidcUseCase.completeAuthorization("code-1", "state-1"))
                .thenReturn(new GatewayOidcUseCase.AuthenticationResult(session(), null, "/dashboard"));
        when(cookieFactory.createSessionCookie(eq("opaque-session-token"), any()))
                .thenReturn(ResponseCookie.from("crm_session", "opaque-session-token")
                        .httpOnly(true).path("/").maxAge(java.time.Duration.ofHours(8)).build());
        when(cookieFactory.createCsrfCookie(eq("csrf-token"), any()))
                .thenReturn(ResponseCookie.from("XSRF-TOKEN", "csrf-token")
                        .path("/").maxAge(java.time.Duration.ofHours(8)).build());

        mockMvc.perform(get("/auth/callback").param("code", "code-1").param("state", "state-1"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/dashboard"))
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("crm_session=")));
    }

    @Test
    void shouldRejectCallbackWithOidcError() throws Exception {
        mockMvc.perform(get("/auth/callback").param("error", "access_denied"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OIDC_ERROR"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void shouldRestartLoginWhenCallbackStateIsStale() throws Exception {
        when(gatewayOidcUseCase.completeAuthorization(anyString(), anyString()))
                .thenThrow(new OidcGatewayException("INVALID_STATE", 400, "State desconhecido, expirado ou reutilizado."));

        mockMvc.perform(get("/auth/callback").param("code", "c").param("state", "old-state"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void shouldRestartLoginWhenCallbackHasNoCodeOrState() throws Exception {
        when(gatewayOidcUseCase.completeAuthorization(nullable(String.class), nullable(String.class)))
                .thenThrow(new OidcGatewayException("INVALID_CALLBACK", 400, "Callback inválido: code/state obrigatórios."));

        mockMvc.perform(get("/auth/callback"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void shouldKeepTokenExchangeFailureAsError() throws Exception {
        when(gatewayOidcUseCase.completeAuthorization(anyString(), anyString()))
                .thenThrow(new OidcGatewayException("TOKEN_EXCHANGE_FAILED", 502, "falha na troca"));

        mockMvc.perform(get("/auth/callback").param("code", "c").param("state", "s"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("TOKEN_EXCHANGE_FAILED"));
    }

    @Test
    void shouldRejectProvisioningRequiredWithoutCookie() throws Exception {
        when(gatewayOidcUseCase.completeAuthorization(anyString(), anyString()))
                .thenThrow(new OidcGatewayException("PROVISIONING_REQUIRED", 403, "sem usuário CRM"));

        mockMvc.perform(get("/auth/callback").param("code", "c").param("state", "s"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROVISIONING_REQUIRED"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void shouldRejectCrmAccessDeniedWithoutCookie() throws Exception {
        when(gatewayOidcUseCase.completeAuthorization(anyString(), anyString()))
                .thenThrow(new CrmAccessDeniedException("Usuário sem acesso ao CRM (crm_enabled=false): conceda acesso explicitamente."));

        mockMvc.perform(get("/auth/callback").param("code", "c").param("state", "s"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CRM_ACCESS_DENIED"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void shouldKeepAuthorizeAndCallbackPublic() throws Exception {
        stubCookies();
        when(gatewayOidcUseCase.beginAuthorization(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.nullable(String.class)))
                .thenReturn(new GatewayOidcUseCase.BeginAuthorization(AUTH_URI, "/"));
        when(gatewayOidcUseCase.completeAuthorization("c", "s"))
                .thenReturn(new GatewayOidcUseCase.AuthenticationResult(session(), null, "/"));

        mockMvc.perform(get("/auth/authorize"))
                .andExpect(status().isFound());
        mockMvc.perform(get("/auth/callback").param("code", "c").param("state", "s"))
                .andExpect(status().isFound());
    }

    @Test
    void shouldRedirectToEndSessionAndClearCookieOnLogout() throws Exception {
        when(cookieFactory.readSessionToken(any())).thenReturn(java.util.Optional.of("opaque-session-token"));
        when(gatewayOidcUseCase.logout(eq("opaque-session-token"), nullable(String.class), nullable(String.class)))
                .thenReturn(new GatewayOidcUseCase.LogoutResult(END_SESSION_URI + "?id_token_hint=hint"));
        when(cookieFactory.createExpiredSessionCookie(any()))
                .thenReturn(ResponseCookie.from("crm_session", "").maxAge(java.time.Duration.ZERO).build());

        mockMvc.perform(get("/auth/logout").cookie(sessionCookie()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(END_SESSION_URI + "?id_token_hint=hint"))
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("crm_session=")));
    }

    @Test
    void shouldClearCookieAndRedirectLocallyWhenNoSessionOnLogout() throws Exception {
        when(cookieFactory.readSessionToken(any())).thenReturn(java.util.Optional.empty());
        when(gatewayOidcUseCase.logout(nullable(String.class), eq("/dashboard"), nullable(String.class)))
                .thenReturn(new GatewayOidcUseCase.LogoutResult("/dashboard"));
        when(cookieFactory.createExpiredSessionCookie(any()))
                .thenReturn(ResponseCookie.from("crm_session", "").maxAge(java.time.Duration.ZERO).build());

        mockMvc.perform(get("/auth/logout").param("post_logout_redirect_uri", "/dashboard"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void shouldRefreshSessionAndReturnNoContent() throws Exception {
        when(cookieFactory.readSessionToken(any())).thenReturn(java.util.Optional.of("opaque-session-token"));
        when(gatewayOidcUseCase.refresh("opaque-session-token"))
                .thenReturn(new GatewayOidcUseCase.RefreshResult(session()));

        mockMvc.perform(post("/auth/refresh").cookie(sessionCookie()))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldRejectRefreshWhenSessionMissing() throws Exception {
        when(cookieFactory.readSessionToken(any())).thenReturn(java.util.Optional.empty());
        when(gatewayOidcUseCase.refresh(null))
                .thenThrow(new OidcGatewayException("SESSION_NOT_FOUND", 401, "Sessão de gateway não encontrada."));

        mockMvc.perform(post("/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));
    }

    @Test
    void shouldRejectGetOnRefreshEndpoint() throws Exception {
        mockMvc.perform(get("/auth/refresh").cookie(sessionCookie()))
                .andExpect(status().isMethodNotAllowed());

        verify(gatewayOidcUseCase, never()).refresh(anyString());
    }

    @Test
    void shouldStillRequireAuthenticationForInternalCurrentUser() throws Exception {
        mockMvc.perform(get("/internal/auth/current-user"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    // ------------------------------------------------------- link-status (7.2)

    @Test
    void shouldReturnPendingFalseWhenNoPendingCookie() throws Exception {
        when(cookieFactory.readPendingLinkToken(any())).thenReturn(java.util.Optional.empty());
        when(gatewayOidcUseCase.linkStatus(null))
                .thenReturn(new GatewayOidcUseCase.LinkStatusResult(false, null));

        mockMvc.perform(get("/auth/link-status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(false))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void shouldReturnPendingTrueWithEmailForValidPendingCookie() throws Exception {
        Cookie pendingCookie = new Cookie("crm_pending_link", "opaque-pending-token");
        when(cookieFactory.readPendingLinkToken(any())).thenReturn(java.util.Optional.of("opaque-pending-token"));
        when(gatewayOidcUseCase.linkStatus("opaque-pending-token"))
                .thenReturn(new GatewayOidcUseCase.LinkStatusResult(true, "ghilherme007@gmail.com"));

        mockMvc.perform(get("/auth/link-status").cookie(pendingCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(true))
                .andExpect(jsonPath("$.email").value("ghilherme007@gmail.com"));
    }

    @Test
    void shouldReturnPendingFalseForExpiredPendingCookie() throws Exception {
        Cookie pendingCookie = new Cookie("crm_pending_link", "expired-token");
        when(cookieFactory.readPendingLinkToken(any())).thenReturn(java.util.Optional.of("expired-token"));
        when(gatewayOidcUseCase.linkStatus("expired-token"))
                .thenReturn(new GatewayOidcUseCase.LinkStatusResult(false, null));

        mockMvc.perform(get("/auth/link-status").cookie(pendingCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(false))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    // ----------------------------------------------------------- link (7.2)

    @Test
    void shouldCompleteLinkAndSetSessionCookiesClearingPendingCookie() throws Exception {
        Cookie pendingCookie = new Cookie("crm_pending_link", "opaque-pending-token");
        when(cookieFactory.readPendingLinkToken(any())).thenReturn(java.util.Optional.of("opaque-pending-token"));
        when(gatewayOidcUseCase.completeLink("opaque-pending-token", "senha-certa"))
                .thenReturn(new GatewayOidcUseCase.LinkResult("/dashboard", session()));
        when(cookieFactory.createSessionCookie(anyString(), any()))
                .thenReturn(ResponseCookie.from("crm_session", "opaque-session-token").build());
        when(cookieFactory.createCsrfCookie(anyString(), any()))
                .thenReturn(ResponseCookie.from("XSRF-TOKEN", "csrf").build());
        when(cookieFactory.createExpiredPendingLinkCookie(any()))
                .thenReturn(ResponseCookie.from("crm_pending_link", "").maxAge(java.time.Duration.ZERO).build());

        mockMvc.perform(post("/auth/link")
                        .cookie(pendingCookie)
                        .contentType("application/json")
                        .content("{\"password\":\"senha-certa\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redirect").value("/dashboard"))
                .andExpect(header().stringValues("Set-Cookie",
                        org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.containsString("crm_session="))))
                .andExpect(header().stringValues("Set-Cookie",
                        org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.containsString("crm_pending_link="))));
    }

    @Test
    void shouldRejectLinkWhenPendingNotFound() throws Exception {
        Cookie pendingCookie = new Cookie("crm_pending_link", "unknown-token");
        when(cookieFactory.readPendingLinkToken(any())).thenReturn(java.util.Optional.of("unknown-token"));
        when(gatewayOidcUseCase.completeLink("unknown-token", "senha"))
                .thenThrow(new OidcGatewayException("LINK_PENDING_NOT_FOUND", 410,
                        "Vínculo pendente expirado ou inexistente."));

        mockMvc.perform(post("/auth/link")
                        .cookie(pendingCookie)
                        .contentType("application/json")
                        .content("{\"password\":\"senha\"}"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("LINK_PENDING_NOT_FOUND"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void shouldRejectLinkWithInvalidCredentials() throws Exception {
        Cookie pendingCookie = new Cookie("crm_pending_link", "opaque-pending-token");
        when(cookieFactory.readPendingLinkToken(any())).thenReturn(java.util.Optional.of("opaque-pending-token"));
        when(gatewayOidcUseCase.completeLink("opaque-pending-token", "senha-errada"))
                .thenThrow(new OidcGatewayException("INVALID_CREDENTIALS", 401,
                        "Senha da conta local inválida."));

        mockMvc.perform(post("/auth/link")
                        .cookie(pendingCookie)
                        .contentType("application/json")
                        .content("{\"password\":\"senha-errada\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }
}