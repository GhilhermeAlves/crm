import { describe, expect, it } from "vitest";
import {
  formatConversationTimestamp,
  formatDaySeparator,
  messageDayKey,
  parseServerDate,
  toServerDateTime,
} from "@/features/communication/omnichannel/utils/messageDates";

// Datas locais convertidas para o formato do servidor, para valer em qualquer fuso.
const server = toServerDateTime;

describe("messageDates", () => {
  it("lê data sem fuso como horário de Brasília", () => {
    expect(parseServerDate("2026-10-19T02:11:49.764").toISOString()).toBe(
      "2026-10-19T05:11:49.764Z",
    );
  });

  it("escreve a data no horário de Brasília, sem fuso", () => {
    expect(toServerDateTime(new Date("2026-12-10T12:00:00Z"))).toBe("2026-12-10T09:00:00");
  });

  it("respeita data que já tem fuso", () => {
    expect(parseServerDate("2026-10-19T02:11:49-03:00").toISOString()).toBe(
      "2026-10-19T05:11:49.000Z",
    );
  });

  it("separa por dia: Hoje, Ontem, dia da semana e data", () => {
    const now = new Date(2026, 9, 19, 15, 0);
    expect(formatDaySeparator(server(new Date(2026, 9, 19, 8, 0)), now)).toBe("Hoje");
    expect(formatDaySeparator(server(new Date(2026, 9, 18, 23, 0)), now)).toBe("Ontem");
    expect(formatDaySeparator(server(new Date(2026, 9, 15, 10, 0)), now)).toBe("quinta-feira");
    expect(formatDaySeparator(server(new Date(2026, 9, 2, 10, 0)), now)).toBe("02/10/2026");
  });

  it("lista de conversas: hora hoje, Ontem, depois data curta", () => {
    const now = new Date(2026, 9, 19, 15, 0);
    expect(formatConversationTimestamp(server(new Date(2026, 9, 19, 9, 5)), now)).toBe("09:05");
    expect(formatConversationTimestamp(server(new Date(2026, 9, 18, 9, 5)), now)).toBe("Ontem");
    expect(formatConversationTimestamp(server(new Date(2026, 9, 2, 9, 5)), now)).toBe("02/10/26");
  });

  it("agrupa mensagens do mesmo dia local", () => {
    expect(messageDayKey(server(new Date(2026, 9, 19, 0, 1)))).toBe(
      messageDayKey(server(new Date(2026, 9, 19, 23, 59))),
    );
  });
});
