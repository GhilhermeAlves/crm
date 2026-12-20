import { describe, it, expect, vi } from "vitest";
import { PlaybookService } from "@/features/sales/playbook/services/playbook.service";

const { getMock, putMock } = vi.hoisted(() => ({ getMock: vi.fn(), putMock: vi.fn() }));

vi.mock("@/lib/api", () => ({
  default: { get: getMock, put: putMock, post: vi.fn() },
}));

describe("PlaybookService", () => {
  it("devolve null nos campos que a API omite, para os itens sem etapa aparecerem", async () => {
    getMock.mockResolvedValue({
      data: {
        version: 1,
        items: [{ id: "o1", kind: "OBJECTION", title: "Está caro", body: "Mostre o valor." }],
      },
    });

    const playbook = await PlaybookService.find("c1", "p1");

    expect(playbook.items[0]).toEqual({
      id: "o1",
      kind: "OBJECTION",
      stageId: null,
      title: "Está caro",
      body: "Mostre o valor.",
      required: false,
      startsOn: null,
      endsOn: null,
    });
  });

  it("normaliza também a resposta ao salvar", async () => {
    putMock.mockResolvedValue({
      data: { version: 2, items: [{ id: "c1", kind: "CASE", body: "Festa", required: false }] },
    });

    const playbook = await PlaybookService.save("c1", "p1", { version: 1, items: [] });

    expect(playbook.items[0].stageId).toBeNull();
    expect(playbook.items[0].title).toBeNull();
  });
});
