import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { PipelineSidebar } from "@/features/sales/pipeline/components/PipelineSidebar";
import { waitingFor } from "@/features/sales/pipeline/components/NewLeadsColumn";
import { initials } from "@/features/sales/pipeline/components/PersonAvatar";
import { NewPipelineDialog } from "@/features/sales/pipeline/components/NewPipelineDialog";
import { loadCardFields, saveCardFields } from "@/features/sales/pipeline/utils/cardFields";
import {
  DEFAULT_DISPLAY,
  itemNames,
  newItemLabel,
} from "@/features/sales/pipeline/utils/pipelineDisplay";
import type { Pipeline } from "@/features/sales/pipeline/types/pipeline.types";

const pipeline = (id: string, name: string) => ({ id, name, active: true }) as Pipeline;
const pipelines = [pipeline("p1", "Vendas"), pipeline("p2", "Agendamentos")];

describe("PipelineSidebar", () => {
  it("lista, filtra pela busca e troca de pipeline", () => {
    const onSelect = vi.fn();
    render(
      <PipelineSidebar
        pipelines={pipelines}
        onCollapse={vi.fn()}
        activeId="p1"
        activeCount={3}
        onSelect={onSelect}
      />,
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

  it("Adicionar pipeline só com permissão e abre o modal", () => {
    const onAdd = vi.fn();
    const { rerender } = render(
      <PipelineSidebar
        pipelines={pipelines}
        onCollapse={vi.fn()}
        activeId="p1"
        activeCount={0}
        onSelect={vi.fn()}
      />,
    );
    expect(screen.queryByText("Adicionar pipeline")).toBeNull();
    rerender(
      <PipelineSidebar
        pipelines={pipelines}
        onCollapse={vi.fn()}
        activeId="p1"
        activeCount={0}
        onSelect={vi.fn()}
        onAdd={onAdd}
      />,
    );
    fireEvent.click(screen.getByText("Adicionar pipeline"));
    expect(onAdd).toHaveBeenCalled();
  });

  it("recolher avisa a página", () => {
    const onCollapse = vi.fn();
    render(
      <PipelineSidebar
        pipelines={pipelines}
        activeId="p1"
        activeCount={0}
        onSelect={vi.fn()}
        onCollapse={onCollapse}
      />,
    );
    fireEvent.click(screen.getByLabelText("Recolher lista de pipelines"));
    expect(onCollapse).toHaveBeenCalled();
  });
});

describe("NewPipelineDialog", () => {
  it("cria a partir do modelo com as etapas dele", () => {
    const onCreate = vi.fn();
    render(<NewPipelineDialog open onOpenChange={vi.fn()} onCreate={onCreate} />);
    fireEvent.click(screen.getByRole("button", { name: /Suporte/ }));
    expect((screen.getByLabelText("Nome do pipeline") as HTMLInputElement).value).toBe("Suporte");
    fireEvent.submit(screen.getByText("Criar pipeline").closest("form")!);
    const sent = onCreate.mock.calls[0][0];
    expect(sent.name).toBe("Suporte");
    expect(sent.stages.map((st: { name: string }) => st.name)).toEqual([
      "Novo chamado",
      "Em análise",
      "Aguardando cliente",
      "Resolvido",
    ]);
    expect(sent.stages[3].probability).toBe(90);
  });

  it("do zero vai sem etapas (o backend usa as padrão)", () => {
    const onCreate = vi.fn();
    render(<NewPipelineDialog open onOpenChange={vi.fn()} onCreate={onCreate} />);
    fireEvent.change(screen.getByLabelText("Nome do pipeline"), { target: { value: "Meu" } });
    fireEvent.submit(screen.getByText("Criar pipeline").closest("form")!);
    expect(onCreate).toHaveBeenCalledWith(
      expect.objectContaining({ name: "Meu", description: undefined, stages: undefined }),
    );
  });
});

describe("NewPipelineDialog › exibição", () => {
  it("gestão vai sem colunas de fechamento e com o nome escolhido", () => {
    const onCreate = vi.fn();
    render(<NewPipelineDialog open onOpenChange={vi.fn()} onCreate={onCreate} />);
    fireEvent.change(screen.getByLabelText("Nome do pipeline"), { target: { value: "Suporte" } });
    fireEvent.change(screen.getByLabelText("Grupo (opcional)"), { target: { value: " Pós " } });
    fireEvent.click(screen.getByRole("button", { name: /Gestão/ }));
    expect(screen.queryByText("Colunas de fechamento")).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: /Caso/ }));
    fireEvent.submit(screen.getByText("Criar pipeline").closest("form")!);
    expect(onCreate.mock.calls[0][0].display).toEqual(
      expect.objectContaining({
        groupName: "Pós",
        kind: "MANAGEMENT",
        itemLabel: "caso",
        itemPlural: "casos",
        showWon: false,
        showLost: false,
      }),
    );
  });

  it("vendas guarda nome e cor das colunas de fechamento", () => {
    const onCreate = vi.fn();
    render(<NewPipelineDialog open onOpenChange={vi.fn()} onCreate={onCreate} />);
    fireEvent.change(screen.getByLabelText("Nome do pipeline"), { target: { value: "Vendas" } });
    fireEvent.change(screen.getAllByLabelText("Nome da coluna de ganho")[0], {
      target: { value: "Fechado" },
    });
    fireEvent.submit(screen.getByText("Criar pipeline").closest("form")!);
    expect(onCreate.mock.calls[0][0].display).toEqual(
      expect.objectContaining({
        kind: "SALES",
        itemLabel: null,
        showWon: true,
        wonName: "Fechado",
        wonColor: "#22c55e",
      }),
    );
  });
});

describe("nome do item", () => {
  it("padrão, escolhido e plural automático", () => {
    expect(newItemLabel(DEFAULT_DISPLAY)).toBe("Novo negócio");
    expect(itemNames({ ...DEFAULT_DISPLAY, itemLabel: "paciente" })).toEqual({
      one: "paciente",
      many: "pacientes",
    });
  });
});

describe("campos do cartão", () => {
  it("guarda por pipeline e o que não está salvo aparece", () => {
    window.localStorage.clear();
    expect(loadCardFields("p1").value).toBe(true);
    saveCardFields("p1", { ...loadCardFields("p1"), value: false });
    expect(loadCardFields("p1").value).toBe(false);
    expect(loadCardFields("p1").avatar).toBe(true);
    expect(loadCardFields("p2").value).toBe(true);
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
