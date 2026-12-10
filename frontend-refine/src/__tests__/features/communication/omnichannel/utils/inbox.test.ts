import { describe, it, expect } from "vitest";
import {
  conversationTitle,
  firstResponseMinutes,
  formatRelativeTime,
  formatWait,
  initials,
  isAutomaticOrigin,
  normalizeCounts,
  waitingSince,
} from "@/features/communication/omnichannel/utils/inbox";

describe("apresentação do Inbox", () => {
  const now = new Date("2026-12-09T12:10:00Z");

  it("completa as contagens que o servidor omitir", () => {
    expect(normalizeCounts({ PENDING: 2 })).toEqual({
      MINE: 0,
      PENDING: 2,
      AI: 0,
      SNOOZED: 0,
      RESOLVED: 0,
      ALL: 0,
    });
    expect(normalizeCounts(undefined).AI).toBe(0);
  });

  it("usa o nome e cai no telefone", () => {
    expect(conversationTitle({ contactName: "Ana", externalPhone: "5511" })).toBe("Ana");
    expect(conversationTitle({ contactName: "  ", externalPhone: "5511" })).toBe("5511");
    expect(conversationTitle({ contactName: null, externalPhone: "5511" })).toBe("5511");
  });

  it("gera iniciais do nome ou dígitos do telefone", () => {
    expect(initials("maria da silva")).toBe("MS");
    expect(initials("Ana")).toBe("A");
    expect(initials("+55 11 99999-0001")).toBe("01");
  });

  it("formata horário relativo", () => {
    expect(formatRelativeTime("2026-12-09T12:09:40Z", now)).toBe("agora");
    expect(formatRelativeTime("2026-12-09T12:07:00Z", now)).toBe("3m");
    expect(formatRelativeTime("2026-12-09T10:00:00Z", now)).toBe("2h");
  });

  it("formata o tempo de espera", () => {
    expect(formatWait(4)).toBe("4 min");
    expect(formatWait(65)).toBe("1h 05");
    expect(formatWait(60 * 50)).toBe("2d");
  });

  it("só conta espera em conversa aberta", () => {
    expect(waitingSince({ status: "OPEN", waitingSince: "2026-12-09T12:00:00Z" })).toBe(
      "2026-12-09T12:00:00Z",
    );
    expect(waitingSince({ status: "CLOSED", waitingSince: "2026-12-09T12:00:00Z" })).toBeNull();
    expect(waitingSince({ status: "OPEN", waitingSince: null })).toBeNull();
  });

  it("calcula a 1ª resposta", () => {
    expect(firstResponseMinutes("2026-12-09T12:00:00Z", "2026-12-09T12:07:30Z")).toBe(7);
    expect(firstResponseMinutes("2026-12-09T12:00:00Z", null)).toBeNull();
  });

  it("reconhece mensagens automáticas", () => {
    expect(isAutomaticOrigin("AI")).toBe(true);
    expect(isAutomaticOrigin("FLOW")).toBe(true);
    expect(isAutomaticOrigin("AGENT")).toBe(false);
    expect(isAutomaticOrigin("CONTACT")).toBe(false);
  });
});
