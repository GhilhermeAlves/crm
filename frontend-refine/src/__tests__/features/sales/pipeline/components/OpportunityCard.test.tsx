import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { ALL_CARD_FIELDS } from "@/features/sales/pipeline/utils/cardFields";
import { OpportunityCard } from "@/features/sales/pipeline/components/OpportunityCard";
import { card } from "../fixtures";

const STAGES = [
  { id: "s0", name: "Prospecção", probability: 45 },
  { id: "s1", name: "Proposta", probability: 60 },
  { id: "s2", name: "Fechamento", probability: 90 },
];
const at = (stageId: string) => card("opp-1", { title: "Contrato anual", value: 1500.5, stageId });

describe("OpportunityCard", () => {
  it("mostra número, título, valor e responsável; a etapa só se ligada", () => {
    const { rerender } = render(<OpportunityCard card={at("s0")} stages={STAGES} canMove />);
    expect(screen.getByText("Contrato anual")).toBeTruthy();
    expect(screen.getByText("#12")).toBeTruthy();
    expect(screen.getByText("1.500,50", { exact: false })).toBeTruthy();
    expect(screen.getByText("Sem responsável")).toBeTruthy();
    expect(screen.queryByText("Prospecção · 45%")).toBeNull();
    rerender(
      <OpportunityCard
        card={at("s0")}
        stages={STAGES}
        fields={{ ...ALL_CARD_FIELDS, stage: true }}
      />,
    );
    expect(screen.getByText("Prospecção · 45%")).toBeTruthy();
  });

  it("sem setas nem Concluir: ganhar e perder ficam no negócio aberto", () => {
    render(<OpportunityCard card={at("s2")} stages={STAGES} canMove canDelete />);
    expect(screen.queryByLabelText("Avançar")).toBeNull();
    expect(screen.queryByLabelText("Mover para trás")).toBeNull();
    expect(screen.queryByText("Concluir")).toBeNull();
    expect(screen.queryByText("Marcar como ganha")).toBeNull();
  });

  it("nova atividade e abrir conversa", () => {
    const onActivity = vi.fn();
    const onOpen = vi.fn();
    render(
      <OpportunityCard card={at("s1")} stages={STAGES} onActivity={onActivity} onOpen={onOpen} />,
    );
    fireEvent.click(screen.getByLabelText("Nova atividade"));
    expect(onActivity).toHaveBeenCalled();
    fireEvent.click(screen.getByLabelText("Abrir conversa"));
    expect(onOpen).toHaveBeenCalledWith("conversation");
    fireEvent.click(screen.getByText("Contrato anual"));
    expect(onOpen).toHaveBeenLastCalledWith();
  });

  it("mover só aparece com permissão", () => {
    const { rerender } = render(<OpportunityCard card={at("s1")} stages={STAGES} />);
    expect(screen.queryByLabelText("Mover para")).toBeNull();
    rerender(<OpportunityCard card={at("s1")} stages={STAGES} canMove />);
    expect(screen.getByLabelText("Mover para")).toBeTruthy();
  });

  it("mostra o selo de parada, e a concluída não tem ícones", () => {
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
    expect(screen.queryByLabelText("Mover para")).toBeNull();
  });
});

describe("OpportunityCard › conversa", () => {
  it("mostra temperatura e sem retorno do cliente", () => {
    const now = Date.now();
    const iso = (daysAgo: number) => new Date(now - daysAgo * 86_400_000).toISOString();
    render(
      <OpportunityCard
        card={card("x", { stageId: "s0", lastInboundAt: iso(3), lastOutboundAt: iso(2) })}
        stages={STAGES}
      />,
    );
    expect(screen.getByText("Morno")).toBeTruthy();
    expect(screen.getByText("Sem retorno do cliente há 2 dias")).toBeTruthy();
  });
});
