package com.becommerce.crm.shared.security.config;

import com.becommerce.crm.shared.tenant.filter.TenantFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final ObjectMapper objectMapper;
    private final KeycloakJwtAuthenticationConverter keycloakJwtAuthenticationConverter;
    private final TenantFilter tenantFilter;
    private final org.springframework.beans.factory.ObjectProvider<
            com.becommerce.crm.integration.application.ApiKeyService> apiKeyService;

    private static final org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver
            DEFAULT_BEARER_RESOLVER =
            new org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver();

    public SecurityConfig(ObjectMapper objectMapper,
                          KeycloakJwtAuthenticationConverter keycloakJwtAuthenticationConverter,
                          TenantFilter tenantFilter,
                          org.springframework.beans.factory.ObjectProvider<
                                  com.becommerce.crm.integration.application.ApiKeyService> apiKeyService) {
        this.objectMapper = objectMapper;
        this.keycloakJwtAuthenticationConverter = keycloakJwtAuthenticationConverter;
        this.tenantFilter = tenantFilter;
        this.apiKeyService = apiKeyService;
    }

    /**
     * Cadeia dedicada a {@code /internal/**} (Sprint 7.2). Valida o JWT do
     * Keycloak (JWKS) mas NÃO executa o {@link KeycloakJwtAuthenticationConverter}
     * (que resolveria/provisionaria o CurrentUser — recursão e efeitos colaterais).
     * O principal é o {@code Jwt} cru: a identidade é derivada das claims pelos
     * endpoints internos. Rede: só o crm-auth-service fala com /internal/**.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain internalSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/internal/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(JwtAuthenticationToken::new))
                .authenticationEntryPoint(jwtAuthenticationEntryPoint(objectMapper))
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(jwtAuthenticationEntryPoint(objectMapper))
                .accessDeniedHandler(jwtAccessDeniedHandler(objectMapper))
            );
        return http.build();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   CorsConfigurationSource corsConfigurationSource) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/register").permitAll()
                .requestMatchers("/api/v1/auth/forgot-password", "/api/v1/auth/reset-password").permitAll()
                .requestMatchers("/api/v1/users/accept-invite").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/invitations/preview").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/invitations/register").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/company-invitations/preview").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/company-invitations/register").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/company-invitations/module-request").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/company-invitations/documents/*/download").permitAll()
                .requestMatchers("/api/v1/public/registration/**").permitAll()
                .requestMatchers("/api/v1/public/forms/**").permitAll()
                .requestMatchers("/api/v1/public/trichology/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/public/email/unsubscribe").permitAll()
                .requestMatchers("/api/v1/omnichannel/whatsapp/webhook").permitAll()
                .requestMatchers("/api/v1/omnichannel/instagram/webhook").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/telegram/webhook/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/public/billing/asaas/webhook").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/public/flow-webhooks/*").permitAll()
                // Handshake do WebSocket: a autenticação é no CONNECT (StompAuthChannelInterceptor).
                .requestMatchers(HttpMethod.GET, "/api/v1/ws").permitAll()
                .requestMatchers("/actuator/**", "/docs/**").permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/api/v1/permissions/**").authenticated()
                .requestMatchers("/api/v1/roles/**").authenticated()
                .requestMatchers("/api/v1/audit/**").authenticated()
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                // Chaves dx_live_ já foram autenticadas pelo ApiKeyAuthenticationFilter: não são JWT.
                .bearerTokenResolver(request -> {
                    String header = request.getHeader("Authorization");
                    return com.becommerce.crm.integration.web.ApiKeyAuthenticationFilter.isApiKey(header)
                            ? null : DEFAULT_BEARER_RESOLVER.resolve(request);
                })
                .jwt(jwt -> jwt
                    .jwtAuthenticationConverter(keycloakJwtAuthenticationConverter)
                )
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(jwtAuthenticationEntryPoint(objectMapper))
                .accessDeniedHandler(jwtAccessDeniedHandler(objectMapper))
            )
            .addFilterAfter(tenantFilter, BearerTokenAuthenticationFilter.class);
        // Chaves dx_live_ (Conexões › Chaves de API). Fora do contexto completo (testes de fatia), não há.
        com.becommerce.crm.integration.application.ApiKeyService keys = apiKeyService.getIfAvailable();
        if (keys != null) {
            http.addFilterBefore(new com.becommerce.crm.integration.web.ApiKeyAuthenticationFilter(keys),
                    BearerTokenAuthenticationFilter.class);
        }

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint(ObjectMapper mapper) {
        return new JwtAuthenticationEntryPoint(mapper);
    }

    @Bean
    public JwtAccessDeniedHandler jwtAccessDeniedHandler(ObjectMapper mapper) {
        return new JwtAccessDeniedHandler(mapper);
    }
}
