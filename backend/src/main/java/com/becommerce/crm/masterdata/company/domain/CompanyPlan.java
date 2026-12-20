package com.becommerce.crm.masterdata.company.domain;

import java.util.EnumSet;
import java.util.Set;

/** Planos comerciais e seus limites padrão; a empresa pode ter limites negociados. */
public enum CompanyPlan {
    ESSENTIAL(1, 1_024, 500, 12_900),
    STARTER(2, 5_120, 2_000, 19_700),
    PROFESSIONAL(5, 25_600, 10_000, 39_700),
    BUSINESS(15, 51_200, 50_000, 79_700),
    ENTERPRISE(50, 512_000, 200_000, 150_000);

    private final int defaultMaxUsers;
    private final int defaultMaxStorageMb;
    private final int defaultMaxContacts;
    private final int defaultMonthlyPriceCents;

    CompanyPlan(int defaultMaxUsers, int defaultMaxStorageMb, int defaultMaxContacts,
             int defaultMonthlyPriceCents) {
        this.defaultMaxUsers = defaultMaxUsers;
        this.defaultMaxStorageMb = defaultMaxStorageMb;
        this.defaultMaxContacts = defaultMaxContacts;
        this.defaultMonthlyPriceCents = defaultMonthlyPriceCents;
    }

    public int defaultMaxUsers() { return defaultMaxUsers; }
    public int defaultMaxStorageMb() { return defaultMaxStorageMb; }
    public int defaultMaxContacts() { return defaultMaxContacts; }
    public int defaultMonthlyPriceCents() { return defaultMonthlyPriceCents; }

    /**
     * Módulos que o plano libera; cada plano inclui os do anterior. Aplicados
     * quando o plano da empresa muda — depois o SUPER_ADMIN ainda pode ligar ou
     * desligar módulos à mão.
     */
    public Set<CompanyModule> defaultModules() {
        EnumSet<CompanyModule> modules = EnumSet.of(
                CompanyModule.PATIENTS, CompanyModule.AGENDA, CompanyModule.AGENDA_SETTINGS,
                CompanyModule.CATALOG, CompanyModule.DOCUMENTS,
                CompanyModule.TASKS, CompanyModule.STORAGE,
                CompanyModule.PEOPLE, CompanyModule.SUPPLIERS, CompanyModule.EMPLOYEES, CompanyModule.LOCATIONS,
                CompanyModule.PATIENT_BILLING,
                // Removido para empresas fora do segmento TRICHOLOGY (CompanyService.applyPlanModules).
                CompanyModule.TRICHOLOGY);
        if (this == ESSENTIAL) return modules;
        modules.addAll(EnumSet.of(
                CompanyModule.FINANCE, CompanyModule.CRM, CompanyModule.SALES, CompanyModule.REPORTS,
                CompanyModule.INVENTORY, CompanyModule.DATA_MIGRATION,
                CompanyModule.CREDIT_SIMULATOR));
        if (this == STARTER) return modules;
        modules.addAll(EnumSet.of(
                CompanyModule.INBOX, CompanyModule.CHANNELS, CompanyModule.FOLLOW_UPS, CompanyModule.CAMPAIGNS,
                CompanyModule.ROLES, CompanyModule.AUDIT,
                // WhatsApp e Telegram vêm dentro de Canais (V214).
                CompanyModule.WHATSAPP, CompanyModule.TELEGRAM));
        if (this == PROFESSIONAL) return modules;
        modules.addAll(EnumSet.of(
                CompanyModule.WORKFLOWS, CompanyModule.ASSISTANT, CompanyModule.AI_AGENT));
        if (this == BUSINESS) return modules;
        return EnumSet.allOf(CompanyModule.class);
    }

    public boolean canAccessAdvancedFeatures() {
        return this == PROFESSIONAL || this == BUSINESS || this == ENTERPRISE;
    }

    public boolean canAccessEnterpriseFeatures() {
        return this == ENTERPRISE;
    }
}
