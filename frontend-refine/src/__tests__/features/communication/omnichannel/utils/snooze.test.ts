import { describe, expect, it } from "vitest";
import { isSnoozed, snoozePresets } from "@/features/communication/omnichannel/utils/snooze";

describe("snooze", () => {
  it("oferece amanhã e a próxima segunda às 9h", () => {
    const wednesday = new Date(2026, 11, 9, 15, 0);
    const presets = snoozePresets(wednesday);
    expect(presets.map((p) => p.label)).toEqual([
      "Em 1 hora",
      "Em 3 horas",
      "Amanhã às 9h",
      "Segunda às 9h",
    ]);
    expect(presets[2].until).toEqual(new Date(2026, 11, 10, 9, 0));
    expect(presets[3].until).toEqual(new Date(2026, 11, 14, 9, 0));
  });

  it("no domingo não repete a segunda; na segunda usa a seguinte", () => {
    expect(snoozePresets(new Date(2026, 11, 13, 15, 0))).toHaveLength(3);
    expect(snoozePresets(new Date(2026, 11, 14, 8, 0))[3].until).toEqual(
      new Date(2026, 11, 21, 9, 0),
    );
  });

  it("só conta como adiada antes do prazo", () => {
    const now = new Date("2026-12-09T12:00:00Z"); // 09:00 em Brasília
    expect(isSnoozed("2026-12-09T09:30:00", now)).toBe(true);
    expect(isSnoozed("2026-12-09T08:59:00", now)).toBe(false);
    expect(isSnoozed(null, now)).toBe(false);
  });
});
