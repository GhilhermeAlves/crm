import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import {
  activeFilterCount,
  BoardToolbar,
  loadSavedFilters,
} from "@/features/sales/pipeline/components/BoardToolbar";

function setup(props: Partial<Parameters<typeof BoardToolbar>[0]> = {}) {
  const onChange = vi.fn();
  const onShowChange = vi.fn();
  render(
    <BoardToolbar
      filters={{ sort: "POSITION" }}
      people={[]}
      onChange={onChange}
      pipelineId="p1"
      show="OPEN"
      onShowChange={onShowChange}
      summary={{ count: 2, value: 1500 }}
      {...props}
    />,
  );
  return { onChange, onShowChange };
}

describe("BoardToolbar", () => {
  beforeEach(() => window.localStorage.clear());

  it("mostra o resumo e troca entre em aberto e concluídos", () => {
    const { onShowChange } = setup();
    expect(screen.getByText(/2 negócios ·/)).toBeTruthy();
    fireEvent.change(screen.getByLabelText("Mostrar:"), { target: { value: "CLOSED" } });
    expect(onShowChange).toHaveBeenCalledWith("CLOSED");
  });

  it("conta os filtros ligados", () => {
    expect(activeFilterCount({ sort: "POSITION", q: "ana" })).toBe(0);
    expect(
      activeFilterCount({ sort: "POSITION", unassigned: true, from: "2026-12-01", stale: true }),
    ).toBe(3);
  });

  it("lê só filtros salvos válidos do pipeline", () => {
    window.localStorage.setItem(
      "crm.pipeline.savedFilters.p1",
      JSON.stringify([{ name: "Meus", filters: { sort: "VALUE" } }, { name: "" }]),
    );
    window.localStorage.setItem("crm.pipeline.savedFilters.p2", "não é json");
    expect(loadSavedFilters("p1")).toEqual([{ name: "Meus", filters: { sort: "VALUE" } }]);
    expect(loadSavedFilters("p2")).toEqual([]);
  });
});
