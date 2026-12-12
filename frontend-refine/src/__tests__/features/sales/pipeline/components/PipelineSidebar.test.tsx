import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { PipelineSidebar } from "@/features/sales/pipeline/components/PipelineSidebar";
import { waitingFor } from "@/features/sales/pipeline/components/NewLeadsColumn";
import { initials } from "@/features/sales/pipeline/components/PersonAvatar";
import type { Pipeline } from "@/features/sales/pipeline/types/pipeline.types";

const pipeline = (id: string, name: string) => ({ id, name, active: true }) as Pipeline;
const pipelines = [pipeline("p1", "Vendas"), pipeline("p2", "Agendamentos")];

describe("PipelineSidebar", () => {
  it("lista, filtra pela busca e troca de pipeline", () => {
    const onSelect = vi.fn();
    render(
      <PipelineSidebar pipelines={pipelines} activeId="p1" activeCount={3} onSelect={onSelect} />,
    );
    expect(screen.getByRole("button", { name: /Vendas/ }).getAttribute("aria-current")).toBe(
      "page",
    );
    expect(screen.getByText("3")).toBeTruthy();
    fireEvent.change(screen.getByLabelText("Buscar pipeline"), { target: { value: "agend" } });
    expect(screen.queryByText("Vendas")).toBeNull();
    fireEvent.click(screen.getByText("Agendamentos"));
    expect(onSelect).toHaveBeenCalledWith("p2");
  });

  it("adiciona pipeline só com permissão", () => {
    const onCreate = vi.fn();
    const { rerender } = render(
      <PipelineSidebar pipelines={pipelines} activeId="p1" activeCount={0} onSelect={vi.fn()} />,
    );
    expect(screen.queryByText("Adicionar pipeline")).toBeNull();
    rerender(
      <PipelineSidebar
        pipelines={pipelines}
        activeId="p1"
        activeCount={0}
        onSelect={vi.fn()}
        onCreate={onCreate}
      />,
    );
    fireEvent.click(screen.getByText("Adicionar pipeline"));
    fireEvent.change(screen.getByLabelText("Nome do pipeline"), {
      target: { value: " Pós-venda " },
    });
    fireEvent.submit(screen.getByText("Salvar").closest("form")!);
    expect(onCreate).toHaveBeenCalledWith("Pós-venda");
  });
});

describe("helpers do quadro", () => {
  it("tempo de espera do lead", () => {
    const now = new Date("2026-12-11T12:00:00Z").getTime();
    expect(waitingFor("2026-12-11T11:45:00Z", now)).toBe("15 min");
    expect(waitingFor("2026-12-11T09:00:00Z", now)).toBe("3 h");
    expect(waitingFor("2026-12-09T12:00:00Z", now)).toBe("2 d");
  });

  it("iniciais do avatar", () => {
    expect(initials("Raquel Alves")).toBe("RA");
    expect(initials("ana")).toBe("A");
    expect(initials("5511999990000")).toBe("?");
    expect(initials(null)).toBe("?");
  });
});
