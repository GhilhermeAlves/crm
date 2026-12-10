import { describe, expect, it } from "vitest";
import { windowStatus } from "@/features/communication/omnichannel/utils/window";

const window = { expiresAt: "2026-12-10T18:00:00" };
const at = (time: string) => new Date(`2026-12-10T${time}-03:00`);

describe("windowStatus", () => {
  it("aberta, acabando nas 2 últimas horas e fechada no limite exato", () => {
    expect(windowStatus(window, at("15:59:59"))?.state).toBe("open");
    expect(windowStatus(window, at("16:00:00"))?.state).toBe("closing");
    expect(windowStatus(window, at("17:59:59"))?.state).toBe("closing");
    expect(windowStatus(window, at("18:00:00"))?.state).toBe("closed");
  });

  it("fechada enquanto o cliente não escreve; sem janela nos outros canais", () => {
    expect(windowStatus({ expiresAt: null })?.state).toBe("closed");
    expect(windowStatus(null)).toBeNull();
  });
});
