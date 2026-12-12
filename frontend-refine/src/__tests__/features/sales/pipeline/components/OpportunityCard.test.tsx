import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";
import { OpportunityCard } from "@/features/sales/pipeline/components/OpportunityCard";
import { card } from "../fixtures";

const STAGES = [
  { id: "s0", name: "Prospecção", probability: 45 },
  { id: "s1", name: "Proposta", probability: 60 },
  { id: "s2", name: "Fechamento", probability: 90 },
];
const at = (stageId: string) => card("opp-1", { title: "Contrato anual", value: 1500.5, stageId });

describe("OpportunityCard (Sprint 11)", () => {
  it("renderiza número, título, valor, cliente e estágio/probabilidade", () => {
    render(<OpportunityCard card={at("s0")} stages={STAGES} canMove canWin canLose />);
    expect(screen.getByText("Contrato anual")).toBeTruthy();
    expect(screen.getByText("#12")).toBeTruthy();
    expect(screen.getByText("1.500,50", { exact: false })).toBeTruthy();
    expect(screen.getByText("Ana Souza")).toBeTruthy();
    expect(screen.getByText("Sem responsável")).toBeTruthy();
    expect(screen.getByText("Prospecção · 45%")).toBeTruthy();
  });

  it("desabilita voltar no primeiro estágio e avançar no último", () => {
    const { rerender } = render(<OpportunityCard card={at("s0")} stages={STAGES} canMove />);
    expect(screen.getByLabelText("Mover para trás").hasAttribute("disabled")).toBe(true);
    expect(screen.getByLabelText("Avançar").hasAttribute("disabled")).toBe(false);
    rerender(<OpportunityCard card={at("s2")} stages={STAGES} canMove />);
    expect(screen.getByLabelText("Mover para trás").hasAttribute("disabled")).toBe(false);
    expect(screen.getByLabelText("Avançar").hasAttribute("disabled")).toBe(true);
  });

  it("exibe Concluir só no último estágio e com permissão", () => {
    const { rerender } = render(
      <OpportunityCard card={at("s2")} stages={STAGES} canWin canLose canDelete />,
    );
    expect(screen.getByText("Concluir")).toBeTruthy();
    rerender(<OpportunityCard card={at("s2")} stages={STAGES} />);
    expect(screen.queryByText("Concluir")).toBeNull();
    rerender(<OpportunityCard card={at("s1")} stages={STAGES} canWin canLose />);
    expect(screen.queryByText("Concluir")).toBeNull();
  });

  it("mostra o selo de parada, e a concluída não tem botões", () => {
    const { rerender } = render(
      <OpportunityCard card={{ ...at("s1"), stale: true }} stages={STAGES} canMove />,
    );
    expect(screen.getByText(/Parada/)).toBeTruthy();
    rerender(
      <OpportunityCard
        card={{ ...at("s2"), status: "WON", closedAt: "2026-12-05T10:00:00" }}
        stages={STAGES}
        canMove
      />,
    );
    expect(screen.getByText("Concluída em 05/12/2026")).toBeTruthy();
    expect(screen.queryByLabelText("Avançar")).toBeNull();
  });
});
