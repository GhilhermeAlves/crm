package com.becommerce.crm.integration.web;

import com.becommerce.crm.integration.application.ApiKeyService;
import com.becommerce.crm.integration.infrastructure.PlatformRepository.ResolvedKey;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * {@code Authorization: Bearer dx_live_...} em /api/v1/** e /mcp: acha a empresa pela
 * chave e autentica como quem a criou, só com as permissões dos pacotes da chave.
 * Outros tokens seguem para o JWT. Não é @Component: entra só na cadeia de segurança.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String ROLE = "API_KEY";

    private final ApiKeyService keys;

    public ApiKeyAuthenticationFilter(ApiKeyService keys) {
        this.keys = keys;
    }

    public static boolean isApiKey(String header) {
        return header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)
                && header.substring(7).trim().startsWith(ApiKeyService.PREFIX);
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !(path.startsWith("/api/v1/") || path.equals("/mcp") || path.startsWith("/mcp/"))
                || !isApiKey(request.getHeader("Authorization"));
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        String key = request.getHeader("Authorization").substring(7).trim();
        ResolvedKey resolved = keys.authenticate(key).orElse(null);
        if (resolved == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"status\":401,\"message\":\"Chave de API inválida ou revogada.\"}");
            return;
        }
        CurrentUser user = new CurrentUser(resolved.createdBy(), null, resolved.companyId(), resolved.companyId(),
                List.of(ROLE), resolved.scopes(), "apikey:" + resolved.keyId(), null, "api-key",
                "Chave de API", null);
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + ROLE));
        resolved.scopes().forEach(p -> authorities.add(new SimpleGrantedAuthority(p)));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, authorities));
        chain.doFilter(request, response);
    }
}
