import { describe, expect, it, vi } from "vitest";
import { createEvent, fireEvent, render, screen } from "@testing-library/react";
import { PipelineBoard } from "@/features/sales/pipeline/components/PipelineBoard";
import { board, card } from "../fixtures";

function setup(props: Partial<Parameters<typeof PipelineBoard>[0]> = {}) {
  const handlers = {
    onMove: vi.fn(),
    onWin: vi.fn(),
    onLost: vi.fn(),
    onDelete: vi.fn(),
    onOpen: vi.fn(),
    onReopen: vi.fn(),
  };
  render(
    <PipelineBoard
      board={board([card("a"), card("b")], [card("c", { stageId: "s2" })])}
      manualOrder
      canMove
      canWin
      canLose
      {...handlers}
      {...props}
    />,
  );
  return handlers;
}

function drag(id: string, to: string, clientY = 0) {
  const dataTransfer = { setData: vi.fn(), effectAllowed: "" };
  fireEvent.dragStart(document.querySelector(`[data-card="${id}"]`)!, { dataTransfer });
  const target = screen.getByRole("region", { name: to });
  fireEvent.dragOver(target, { dataTransfer });
  // O jsdom não leva clientY nos eventos de arrastar.
  const drop = createEvent.drop(target, { dataTransfer });
  Object.defineProperty(drop, "clientY", { value: clientY });
  fireEvent(target, drop);
}

describe("PipelineBoard", () => {
  it("solta o cartão na outra etapa, abaixo do cartão sob o mouse", () => {
    const { onMove } = setup();
    drag("a", "Etapa s2", 10);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ id: "a" }), "s2", "c");
  });

  it("ignora soltar no mesmo lugar", () => {
    const { onMove } = setup();
    drag("a", "Etapa s1", 0);
    expect(onMove).not.toHaveBeenCalled();
  });

  it("fora da ordem manual, não escolhe lugar nem reordena a coluna", () => {
    const { onMove } = setup({ manualOrder: false });
    drag("a", "Etapa s1", 10);
    expect(onMove).not.toHaveBeenCalled();
    drag("a", "Etapa s2", 10);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ id: "a" }), "s2", undefined);
  });

  it("ganha e perde a partir de qualquer etapa", () => {
    const { onWin, onLost, onMove } = setup();
    drag("a", "Ganhas");
    expect(onWin).toHaveBeenLastCalledWith(expect.objectContaining({ id: "a" }));
    drag("c", "Ganhas");
    expect(onWin).toHaveBeenLastCalledWith(expect.objectContaining({ id: "c" }));
    drag("a", "Perdidas");
    expect(onLost).toHaveBeenCalledTimes(1);
    expect(onMove).not.toHaveBeenCalled();
  });

  it("o cartão não tem setas; muda de etapa pelo Mover para ou arrastando", () => {
    setup();
    expect(screen.queryByLabelText("Avançar")).toBeNull();
    expect(screen.getAllByLabelText("Mover para").length).toBeGreaterThan(0);
  });

  it("sem permissão, o cartão não arrasta", () => {
    setup({ canMove: false, canWin: false, canLose: false });
    expect(document.querySelector('[data-card="a"]')!.getAttribute("draggable")).toBe("false");
  });
});

describe("PipelineBoard › Novo negócio por coluna", () => {
  it("só as etapas têm o botão e ele leva a etapa da coluna", () => {
    const onCreate = vi.fn();
    setup({ onCreate });
    const buttons = screen.getAllByRole("button", { name: "Novo negócio" });
    expect(buttons).toHaveLength(2);
    fireEvent.click(buttons[1]);
    expect(onCreate).toHaveBeenCalledWith("s2");
  });

  it("sem permissão de criar não mostra o botão", () => {
    setup();
    expect(screen.queryByRole("button", { name: "Novo negócio" })).toBeNull();
  });
});

describe("PipelineBoard › exibição do pipeline", () => {
  it("esconde as colunas de fechamento desligadas e usa o nome do item", () => {
    setup({
      onCreate: vi.fn(),
      display: {
        groupName: null,
        kind: "MANAGEMENT",
        itemLabel: "caso",
        itemPlural: "casos",
        showWon: false,
        wonName: null,
        wonColor: null,
        showLost: true,
        lostName: "Arquivado",
        lostColor: null,
      },
    });
    expect(screen.queryByRole("region", { name: "Ganhas" })).toBeNull();
    expect(screen.getByRole("region", { name: "Arquivado" })).toBeTruthy();
    expect(screen.getAllByRole("button", { name: "Novo caso" })).toHaveLength(2);
  });
});
