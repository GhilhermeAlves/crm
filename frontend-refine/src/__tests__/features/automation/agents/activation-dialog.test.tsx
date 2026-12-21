import { describe, it, expect, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import { ActivationDialog } from "@/features/automation/agents/components/ActivationDialog";
import type { AgentProfile } from "@/features/automation/agents/types/agents.types";

vi.mock("@/features/automation/agents/hooks/useAgents", () => ({
  useAgentReadiness: () => ({
    isLoading: false,
    data: {
      readinessPercent: 86,
      blockers: [{ code: "NO_CHANNEL", label: "Vincule um número", ok: true }],
      recommendations: [{ code: "NO_INTENTS", label: "Cadastre as intenções", ok: false }],
    },
  }),
  useSetAgentStatus: () => ({ mutate: vi.fn(), isPending: false }),
}));

const base = {
  id: "a1",
  name: "Ana",
  active: true,
  settings: null,
} as unknown as AgentProfile;

describe("ActivationDialog", () => {
  it("com o agente desligado, oferece ligar para todos", () => {
    render(<ActivationDialog agent={{ ...base, active: false }} onOpenChange={vi.fn()} />);
    expect(screen.getByText("Ligar o Agente de IA para todos")).toBeTruthy();
    expect(screen.getByRole("button", { name: "Ligar para todos" })).toBeTruthy();
  });

  it("com o agente já ligado, mostra só o que falta configurar", () => {
    render(<ActivationDialog agent={base} onOpenChange={vi.fn()} />);
    expect(screen.getByText("O que falta configurar")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Ligar para todos" })).toBeNull();
    expect(screen.getByRole("button", { name: "Fechar" })).toBeTruthy();
    expect(screen.getByText("Cadastre as intenções")).toBeTruthy();
  });
});
