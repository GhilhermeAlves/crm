import { describe, it, expect } from "vitest";
import {
  planCoveringModules,
  tenantPlanModules,
} from "@/features/identity/tenants/schemas/tenant.schema";

describe("tenantPlanModules (espelho do backend)", () => {
  it("Essencial é a parte clínica básica, sem comercial", () => {
    expect(tenantPlanModules.essential).toEqual([
      "PATIENTS",
      "AGENDA",
      "AGENDA_SETTINGS",
      "CATALOG",
      "DOCUMENTS",
      "TASKS",
      "STORAGE",
      "PEOPLE",
      "SUPPLIERS",
      "EMPLOYEES",
      "LOCATIONS",
      "PATIENT_BILLING",
    ]);
    expect(tenantPlanModules.essential).not.toContain("CRM");
  });

  it("cada plano inclui o anterior e o Enterprise libera tudo", () => {
    const order = ["essential", "starter", "professional", "business", "enterprise"] as const;
    for (let i = 1; i < order.length; i++) {
      const prev = tenantPlanModules[order[i - 1]];
      expect(tenantPlanModules[order[i]]).toEqual(expect.arrayContaining(prev));
    }
    // 21 + Canais + Pessoas, Fornecedores, Funcionários, Localidades, Cobrança de pacientes,
    // Simulador de crédito, WhatsApp e Telegram (espelho do backend).
    expect(new Set(tenantPlanModules.enterprise).size).toBe(30);
  });
});

describe("planCoveringModules", () => {
  it("escolhe o menor plano que tem todos os módulos marcados", () => {
    expect(planCoveringModules(["AGENDA", "PEOPLE", "PATIENT_BILLING"])).toBe("essential");
    expect(planCoveringModules(["AGENDA", "FINANCE"])).toBe("starter");
    expect(planCoveringModules(["AGENDA", "INBOX"])).toBe("professional");
    expect(planCoveringModules(["AGENDA", "AI_AGENT"])).toBe("business");
  });

  it("módulos fora de todos os planos não sobem o plano", () => {
    expect(planCoveringModules(["AGENDA", "TRICHOLOGY", "CARD_FEES"])).toBe("essential");
    expect(planCoveringModules([])).toBe("essential");
  });
});
