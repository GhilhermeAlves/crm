import { describe, expect, it } from "vitest";
import { agentLabel } from "@/features/communication/omnichannel/types/omnichannel.types";

describe("agentLabel", () => {
  it("usa o primeiro nome do agente", () => {
    expect(agentLabel("Ana - Recepção")).toBe("Ana");
    expect(agentLabel("Lucas · Qualificação SDR")).toBe("Lucas");
    expect(agentLabel("Bia")).toBe("Bia");
  });

  it("sem agente mostra IA", () => {
    expect(agentLabel(null)).toBe("IA");
    expect(agentLabel("  ")).toBe("IA");
  });
});
