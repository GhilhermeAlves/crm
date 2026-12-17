package com.becommerce.crm.shared.tenant.context;

import java.util.UUID;

public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT_COMPANY = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_KEYCLOAK_SUB = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_IDENTITY_EMAIL = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_RESET_TOKEN = new ThreadLocal<>();

    private static final ThreadLocal<String> SEGMENT_OVERRIDE = new ThreadLocal<>();

    private TenantContext() {}

    public static void setCompanyId(UUID companyId) {
        CURRENT_COMPANY.set(companyId);
    }

    public static UUID getCompanyId() {
        return CURRENT_COMPANY.get();
    }

    public static boolean hasCompanyId() {
        return CURRENT_COMPANY.get() != null;
    }

    /** Limpa apenas a empresa (sem afetar os demais contextos de bootstrap). */
    public static void clearCompanyId() {
        CURRENT_COMPANY.remove();
    }

    /**
     * Sub do usuário autenticado no Keycloak, usado no bootstrap de identidade:
     * permite ler a própria linha em {@code users} via
     * {@code app.current_keycloak_sub} ANTES de o {@code company_id} ser conhecido
     * (RLS FORCE). Definido pelo resolver de {@code CurrentUser}.
     */
    public static void setKeycloakSub(String keycloakSub) {
        CURRENT_KEYCLOAK_SUB.set(keycloakSub);
    }

    public static String getKeycloakSub() {
        return CURRENT_KEYCLOAK_SUB.get();
    }

    public static boolean hasKeycloakSub() {
        return CURRENT_KEYCLOAK_SUB.get() != null && !CURRENT_KEYCLOAK_SUB.get().isBlank();
    }

    /** Limpa apenas o sub do Keycloak (sem afetar os demais contextos). */
    public static void clearKeycloakSub() {
        CURRENT_KEYCLOAK_SUB.remove();
    }

    /**
     * E-mail da identidade autenticada (claim {@code email} do JWT), usado no
     * bootstrap de identidade por e-mail (V024): permite ler e vincular a
     * PRÓPRIA linha em {@code users} via {@code app.current_identity_email}
     * antes de o {@code company_id} ser conhecido (RLS FORCE). Definido pela
     * resolução de {@code CurrentUser} e pelos endpoints internos de identidade.
     */
    public static void setIdentityEmail(String identityEmail) {
        CURRENT_IDENTITY_EMAIL.set(identityEmail);
    }

    public static String getIdentityEmail() {
        return CURRENT_IDENTITY_EMAIL.get();
    }

    public static boolean hasIdentityEmail() {
        return CURRENT_IDENTITY_EMAIL.get() != null && !CURRENT_IDENTITY_EMAIL.get().isBlank();
    }

    /** Limpa apenas o e-mail de identidade (sem afetar os demais contextos). */
    public static void clearIdentityEmail() {
        CURRENT_IDENTITY_EMAIL.remove();
    }

    /**
     * Token de redefinição de senha (Sprint 7.4) cuja POSSE é provada pela
     * chamada anônima a {@code POST /api/v1/auth/reset-password}. Usado no
     * bootstrap RLS: permite ao app localizar o token e o usuário dono durante
     * o fluxo de reset (antes de qualquer {@code company_id} ser conhecido).
     *
     * <p>O GUC {@code app.current_reset_token} só é definido pelo datasource
     * quando este valor está presente no ThreadLocal — o reset é o ÚNICO ponto
     * que o popula, no escopo da requisição anônima.
     */
    public static void setResetToken(String resetToken) {
        CURRENT_RESET_TOKEN.set(resetToken);
    }

    public static String getResetToken() {
        return CURRENT_RESET_TOKEN.get();
    }

    public static boolean hasResetToken() {
        return CURRENT_RESET_TOKEN.get() != null && !CURRENT_RESET_TOKEN.get().isBlank();
    }

    public static void clearResetToken() {
        CURRENT_RESET_TOKEN.remove();
    }

    /**
     * Especialidade em que a sessão deve agir (V210). Sem valor, o banco usa a ativa da empresa.
     * Só para processos que precisam alcançar a inativa, como um pagamento recebido do Asaas.
     */
    public static void setSegmentOverride(String segment) {
        SEGMENT_OVERRIDE.set(segment);
    }

    public static String getSegmentOverride() {
        return SEGMENT_OVERRIDE.get();
    }

    public static void clearSegmentOverride() {
        SEGMENT_OVERRIDE.remove();
    }

    public static void clear() {
        CURRENT_COMPANY.remove();
        SEGMENT_OVERRIDE.remove();
        CURRENT_KEYCLOAK_SUB.remove();
        CURRENT_IDENTITY_EMAIL.remove();
        CURRENT_RESET_TOKEN.remove();
    }
}
