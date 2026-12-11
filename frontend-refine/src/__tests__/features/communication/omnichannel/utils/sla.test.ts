import { describe, expect, it } from "vitest";
import { slaStatus } from "@/features/communication/omnichannel/utils/sla";

const sla = {
  firstRespondedAt: null,
  firstAttentionAt: "2026-12-10T10:05:00",
  firstCriticalAt: "2026-12-10T10:15:00",
  resolutionAttentionAt: null,
  resolutionCriticalAt: null,
  paused: false,
};
const at = (time: string) => new Date(`2026-12-10T${time}:00-03:00`);

describe("slaStatus", () => {
  it("passa por três níveis até responder", () => {
    expect(slaStatus(sla, at("10:04"))?.level).toBe("ok");
    expect(slaStatus(sla, at("10:05"))?.level).toBe("attention");
    expect(slaStatus(sla, at("10:27"))).toEqual({ level: "critical", text: "Atrasado 12 min" });
  });

  it("depois da resposta, mostra o prazo para finalizar", () => {
    const answered = { ...sla, firstRespondedAt: "2026-12-10T10:20:00" };
    expect(slaStatus(answered, at("10:27"))).toBeNull();
    const both = {
      ...answered,
      resolutionAttentionAt: "2026-12-10T11:00:00",
      resolutionCriticalAt: "2026-12-10T12:00:00",
    };
    expect(slaStatus(both, at("11:30"))?.level).toBe("attention");
    expect(slaStatus(both, at("13:05"))?.text).toBe("Finalizar: atrasado 1h 05");
  });

  it("não mostra nada sem prazo ou com a contagem parada", () => {
    expect(slaStatus(null)).toBeNull();
    expect(slaStatus({ ...sla, paused: true }, at("12:00"))).toBeNull();
  });
});
