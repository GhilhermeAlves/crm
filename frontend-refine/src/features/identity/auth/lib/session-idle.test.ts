import { describe, expect, it } from "vitest";
import {
  SESSION_IDLE_LIMIT_MS,
  SESSION_IDLE_WARNING_MS,
  parseLastActivity,
  resolveIdlePhase,
} from "./session-idle";

describe("resolveIdlePhase", () => {
  const start = 1_000_000;

  it("fica ativa até completar 1h sem uso", () => {
    const now = start + SESSION_IDLE_LIMIT_MS - 1;
    expect(resolveIdlePhase(start, now)).toEqual({ phase: "active" });
  });

  it("ao completar 1h mostra a contagem de 1 minuto em segundos", () => {
    const now = start + SESSION_IDLE_LIMIT_MS;
    expect(resolveIdlePhase(start, now)).toEqual({ phase: "warning", secondsLeft: 60 });
    expect(resolveIdlePhase(start, now + 59_500)).toEqual({ phase: "warning", secondsLeft: 1 });
  });

  it("expira quando a contagem termina (1h + 1 min)", () => {
    expect(
      resolveIdlePhase(start, start + SESSION_IDLE_LIMIT_MS + SESSION_IDLE_WARNING_MS),
    ).toEqual({ phase: "expired" });
  });

  it("expira direto quando o computador volta depois do limite", () => {
    expect(resolveIdlePhase(start, start + 3 * SESSION_IDLE_LIMIT_MS)).toEqual({
      phase: "expired",
    });
  });
});

describe("parseLastActivity", () => {
  it("aceita só números positivos", () => {
    expect(parseLastActivity("1700000000000")).toBe(1700000000000);
    expect(parseLastActivity(null)).toBeNull();
    expect(parseLastActivity("abc")).toBeNull();
    expect(parseLastActivity("0")).toBeNull();
  });
});
