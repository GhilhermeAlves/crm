import { describe, expect, it } from "vitest";
import {
  daysWithoutReply,
  moveCard,
  shiftTarget,
  stageAge,
  temperature,
} from "@/features/sales/pipeline/utils/board";
import { board, card } from "../fixtures";

const ids = (b: ReturnType<typeof board>, index: number) => b.columns[index].cards.map((c) => c.id);

describe("quadro do funil", () => {
  it("leva o cartão e os totais para a outra coluna", () => {
    const before = board([card("a", { stale: true }), card("b")], [card("c", { stageId: "s2" })]);
    const after = moveCard(before, "a", "s2", "c");

    expect(ids(after, 0)).toEqual(["b"]);
    expect(ids(after, 1)).toEqual(["c", "a"]);
    expect(after.columns.map((c) => [c.total, c.value, c.stale]).slice(0, 2)).toEqual([
      [1, 100, 0],
      [2, 200, 0],
    ]);
    expect(after.columns[1].cards[1].stageId).toBe("s2");
    // O quadro anterior fica intacto para poder voltar atrás.
    expect(ids(before, 0)).toEqual(["a", "b"]);
  });

  it("troca de lugar na coluna sem mexer nos totais", () => {
    const after = moveCard(board([card("a"), card("b"), card("c")]), "a", "s1", "b");
    expect(ids(after, 0)).toEqual(["b", "a", "c"]);
    expect(after.columns[0].total).toBe(3);
    expect(ids(moveCard(after, "c", "s1"), 0)).toEqual(["c", "b", "a"]);
  });

  it("sobe e desce um lugar, e para nas pontas", () => {
    const cards = [card("a"), card("b"), card("c")];
    expect(shiftTarget(cards, "c", -1)).toEqual({ afterId: "a" });
    expect(shiftTarget(cards, "b", -1)).toEqual({ afterId: undefined });
    expect(shiftTarget(cards, "a", 1)).toEqual({ afterId: "b" });
    expect(shiftTarget(cards, "a", -1)).toBeNull();
    expect(shiftTarget(cards, "c", 1)).toBeNull();
  });

  it("descreve o tempo na etapa", () => {
    const now = new Date("2026-12-10T15:00:00");
    expect(stageAge("2026-12-10T09:00:00", now)).toBe("Na etapa desde hoje");
    expect(stageAge("2026-12-09T15:00:00", now)).toBe("Na etapa há 1 dia");
    expect(stageAge("2026-12-05T09:00:00", now)).toBe("Na etapa há 5 dias");
  });
});

describe("temperatura e retorno do cliente", () => {
  const now = new Date("2026-12-11T12:00:00");

  it("temperatura pela última mensagem do cliente", () => {
    expect(temperature(null, now)).toBeNull();
    expect(temperature("2026-12-11T08:00:00", now)).toBe("HOT");
    expect(temperature("2026-12-09T08:00:00", now)).toBe("WARM");
    expect(temperature("2026-11-20T08:00:00", now)).toBe("COLD");
  });

  it("sem retorno só quando falamos por último", () => {
    expect(daysWithoutReply({}, now)).toBeNull();
    expect(
      daysWithoutReply(
        { lastInboundAt: "2026-12-10T10:00:00", lastOutboundAt: "2026-12-09T10:00:00" },
        now,
      ),
    ).toBeNull();
    expect(
      daysWithoutReply(
        { lastInboundAt: "2026-12-08T10:00:00", lastOutboundAt: "2026-12-09T10:00:00" },
        now,
      ),
    ).toBe(2);
    expect(daysWithoutReply({ lastOutboundAt: "2026-12-11T09:00:00" }, now)).toBe(0);
  });
});
