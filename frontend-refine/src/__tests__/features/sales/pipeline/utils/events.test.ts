import { describe, expect, it } from "vitest";
import { eventText } from "@/features/sales/pipeline/utils/events";
import type { OpportunityEvent } from "@/features/sales/pipeline/types/pipeline.types";

const text = (type: OpportunityEvent["type"], from: string | null, to: string | null) =>
  eventText({ id: "e", type, from, to, note: null, actorName: null, createdAt: "" }).replace(
    /\u00a0/g,
    " ",
  );

describe("eventText", () => {
  it("descreve cada mudança com valores legíveis", () => {
    expect(text("STAGE", "Novo", "Proposta")).toBe("Etapa: de Novo para Proposta");
    expect(text("VALUE", "150.00", "1200.50")).toBe("Valor: de R$ 150,00 para R$ 1.200,50");
    expect(text("ASSIGNEE", null, "Ana")).toBe("Responsável: de nada para Ana");
    expect(text("CLOSE_DATE", null, "2026-12-20")).toBe(
      "Previsão de fechamento: de nada para 20/12/2026",
    );
    expect(text("REOPENED", "Novo", "Novo")).toBe("Oportunidade reaberta em Novo");
  });
});
