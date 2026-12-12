import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import {
  FlowsCard,
  draftProblem,
  waitLabel,
} from "@/features/communication/omnichannel/components/FlowsCard";
import { RunFlowDialog } from "@/features/communication/omnichannel/components/thread/RunFlowDialog";
import { FlowRunBar } from "@/features/communication/omnichannel/components/thread/FlowRunBar";
import { eventText } from "@/features/communication/omnichannel/utils/timeline";
import type { ConversationEvent } from "@/features/communication/omnichannel/types/omnichannel.types";

const { change, start, stop, state } = vi.hoisted(() => ({
  change: vi.fn(),
  start: vi.fn(),
  stop: vi.fn(),
  state: { flows: [] as unknown[], run: null as unknown },
}));

vi.mock("@/features/communication/omnichannel/hooks/useFlows", () => ({
  useFlows: () => ({ data: state.flows, isLoading: false, isError: false }),
  useChangeFlow: () => ({ mutate: change, isPending: false }),
  useConversationFlow: () => ({ data: state.run }),
  useStartFlow: () => ({ mutate: start, isPending: false }),
  useStopFlow: () => ({ mutate: stop, isPending: false }),
}));
vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useQueues: () => ({ data: [{ id: "q-1", name: "Comercial" }] }),
  useInboxAgents: () => ({ data: [{ id: "u-1", name: "Ana" }] }),
}));

const retorno = {
  id: "f-1",
  name: "Retorno",
  stopOnReply: true,
  steps: [{ type: "MESSAGE", text: "Oi!" }, { type: "WAIT", minutes: 1440 }, { type: "RESOLVE" }],
};

beforeEach(() => {
  vi.clearAllMocks();
  state.flows = [];
  state.run = null;
});

describe("FlowsCard", () => {
  it("monta mensagem → espera em horas → setor e salva", () => {
    render(<FlowsCard canEdit />);
    fireEvent.click(screen.getByRole("button", { name: /Novo fluxo/ }));
    expect(screen.getByRole("button", { name: "Salvar" }).hasAttribute("disabled")).toBe(true);

    fireEvent.change(screen.getByLabelText("Nome"), { target: { value: " Boas-vindas " } });
    fireEvent.change(screen.getByLabelText("Mensagem do passo 1"), { target: { value: "Olá!" } });
    fireEvent.click(screen.getByRole("button", { name: /Adicionar passo/ }));
    fireEvent.change(screen.getByLabelText("Tipo do passo 2"), { target: { value: "WAIT" } });
    fireEvent.change(screen.getByLabelText("Unidade da espera do passo 2"), {
      target: { value: "hours" },
    });
    fireEvent.change(screen.getByLabelText("Tempo de espera do passo 2"), {
      target: { value: "2" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Adicionar passo/ }));
    fireEvent.change(screen.getByLabelText("Tipo do passo 3"), { target: { value: "QUEUE" } });
    fireEvent.change(screen.getByLabelText("Setor do passo 3"), { target: { value: "q-1" } });
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));

    expect(change).toHaveBeenCalledWith(
      {
        type: "save",
        id: undefined,
        request: {
          name: "Boas-vindas",
          stopOnReply: true,
          steps: [
            { type: "MESSAGE", text: "Olá!" },
            { type: "WAIT", minutes: 120 },
            { type: "QUEUE", queueId: "q-1" },
          ],
        },
      },
      expect.any(Object),
    );
  });

  it("lista os passos de cada fluxo e esconde edição sem permissão", () => {
    state.flows = [retorno];
    render(<FlowsCard canEdit={false} />);
    expect(
      screen.getByText("Enviar mensagem → Esperar 1 dia(s) → Finalizar conversa"),
    ).toBeTruthy();
    expect(screen.queryByRole("button", { name: /Novo fluxo/ })).toBeNull();
  });

  it("explica o que falta e formata a espera", () => {
    expect(draftProblem({ name: "", stopOnReply: true, steps: [] })).toBe("Dê um nome ao fluxo.");
    expect(
      draftProblem({ name: "X", stopOnReply: true, steps: [{ type: "ASSIGN", userId: null }] }),
    ).toBe("Complete o passo 1.");
    expect(waitLabel(90)).toBe("90 min");
    expect(waitLabel(180)).toBe("3 hora(s)");
  });
});

describe("Fluxo na conversa", () => {
  it("escolhe o fluxo e inicia", () => {
    state.flows = [retorno];
    render(<RunFlowDialog conversationId="c-1" open onOpenChange={vi.fn()} />);
    fireEvent.click(screen.getByRole("radio"));
    expect(screen.getByText("Para sozinho se o cliente responder.")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Iniciar" }));
    expect(start).toHaveBeenCalledWith("f-1", expect.any(Object));
  });

  it("mostra o passo atual e para", () => {
    state.run = {
      id: "r-1",
      flowName: "Retorno",
      step: 2,
      totalSteps: 3,
      nextRunAt: null,
      startedByName: "Ana",
    };
    render(<FlowRunBar conversationId="c-1" canStop />);
    expect(screen.getByRole("status").textContent).toContain("passo 2 de 3");
    fireEvent.click(screen.getByRole("button", { name: "Parar" }));
    expect(stop).toHaveBeenCalled();
  });

  it("linha do tempo diferencia quem parou de parada automática", () => {
    const ev = (actorName: string | null, detail: string) =>
      ({ id: "e", type: "FLOW_STOPPED", actorName, detail, createdAt: "" }) as ConversationEvent;
    expect(eventText(ev("Ana", "Retorno"))).toBe("Ana parou o fluxo Retorno");
    expect(eventText(ev(null, "Retorno — O cliente respondeu."))).toBe(
      "Fluxo parado: Retorno — O cliente respondeu.",
    );
  });
});
