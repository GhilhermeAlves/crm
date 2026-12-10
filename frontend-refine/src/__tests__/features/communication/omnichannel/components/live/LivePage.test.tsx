import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";

const { assign, perms } = vi.hoisted(() => ({ assign: vi.fn(), perms: vi.fn() }));

const conversation = (id: string, contactName: string, assigneeId: string | null) => ({
  id,
  contactName,
  externalPhone: "5511999990000",
  status: "OPEN",
  assigneeId,
  waitingSince: "2026-12-10T14:50:00",
});

vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useOmnichannelPermissions: perms,
  useNow: () => new Date("2026-12-10T15:00:00-03:00"),
  useConversationAction: () => ({ mutate: assign, isPending: false }),
}));
vi.mock("@/features/communication/omnichannel/hooks/useMonitor", () => ({
  useMonitorSummary: () => ({
    data: {
      waiting: 1,
      overdue: 2,
      windowClosing: 0,
      customerWaiting: 1,
      answered: 0,
      longestWaitSince: "2026-12-10T14:40:00",
      resolvedToday: 9,
      averageWaitSeconds: 600,
      averageHandleSeconds: null,
      messagesLastHour: 33,
      online: 1,
      paused: 0,
    },
  }),
  useMonitorBoard: () => ({
    data: {
      queue: [conversation("c-1", "Maria", null)],
      agents: [
        {
          userId: "u-1",
          name: "Ana",
          presence: "ONLINE",
          conversations: [conversation("c-2", "João", "u-1")],
        },
        { userId: "u-2", name: "Bruno", presence: "OFFLINE", conversations: [] },
      ],
      truncated: false,
    },
  }),
  useMonitorArrivals: () => ({
    data: [
      {
        conversationId: "c-1",
        number: 42,
        openedAt: "2026-12-10T14:40:00",
        contactName: "Maria",
        externalPhone: "5511",
        channelName: "WhatsApp",
        queueName: null,
        assigneeName: null,
        firstRespondedAt: null,
        closedAt: null,
      },
    ],
  }),
}));

import LivePage from "@/app/(dashboard)/live/page";

const drop = (column: string, id: string) =>
  fireEvent.drop(screen.getByRole("region", { name: column }), {
    dataTransfer: { getData: () => id },
  });

describe("LivePage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    perms.mockReturnValue({ canMonitor: true, canTakeover: true });
  });

  it("mostra os indicadores e a fila", () => {
    render(<LivePage />);
    expect(screen.getByText("Atrasadas").parentElement?.textContent).toContain("2");
    expect(screen.getByText("Maior espera").parentElement?.textContent).toContain("20 min");
    expect(screen.getByText("Tempo médio de atendimento").parentElement?.textContent).toContain(
      "—",
    );
    const queue = screen.getByRole("region", { name: "Aguardando" });
    expect(within(queue).getByRole("link", { name: "Maria" })).toBeTruthy();
  });

  it("encaminha arrastando da fila e ignora soltar na mesma coluna ou na fila", () => {
    render(<LivePage />);
    drop("Ana", "c-2");
    drop("Aguardando", "c-2");
    expect(assign).not.toHaveBeenCalled();
    drop("Ana", "c-1");
    expect(assign).toHaveBeenCalledWith({
      conversationId: "c-1",
      action: { type: "assign", userId: "u-1" },
    });
  });

  it("encaminha também pela lista do cartão, inclusive para quem está desconectado", () => {
    render(<LivePage />);
    expect(screen.queryByRole("region", { name: "Bruno" })).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "Mostrar mais 1 da equipe" }));
    expect(screen.getByRole("region", { name: "Bruno" })).toBeTruthy();
    fireEvent.change(screen.getByLabelText("Encaminhar Maria"), { target: { value: "u-2" } });
    expect(assign.mock.calls[0][0].action).toEqual({ type: "assign", userId: "u-2" });
  });

  it("lista as entradas do dia", () => {
    render(<LivePage />);
    fireEvent.mouseDown(screen.getByRole("tab", { name: "Entradas" }));
    expect(screen.getByRole("cell", { name: "42" })).toBeTruthy();
    expect(screen.getByText("Aguardando resposta")).toBeTruthy();
  });

  it("sem permissão, não mostra nada do painel", () => {
    perms.mockReturnValue({ canMonitor: false });
    render(<LivePage />);
    expect(screen.getByText("Você não tem acesso ao painel ao vivo.")).toBeTruthy();
    expect(screen.queryByText("Atrasadas")).toBeNull();
  });
});
