import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";

const ME = "11111111-1111-4111-8111-111111111111";
const BRUNO = "22222222-2222-4222-8222-222222222222";

const { useTaskBoard, createTask, can } = vi.hoisted(() => ({
  useTaskBoard: vi.fn(),
  createTask: vi.fn(),
  can: vi.fn(),
}));

vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { id: "11111111-1111-4111-8111-111111111111", companyId: "co-1" } }),
}));
vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can }),
}));
vi.mock("@/features/masterdata/contacts/hooks/useContacts", () => ({
  useContacts: () => ({ data: [] }),
}));
vi.mock("@/features/sales/tasks/hooks/useTasks", () => ({
  TASK_PAGE_SIZE: 100,
  useTaskBoard,
  useTaskAssignees: () => ({
    data: [
      { id: "11111111-1111-4111-8111-111111111111", name: "Ana" },
      { id: "22222222-2222-4222-8222-222222222222", name: "Bruno" },
    ],
  }),
  useTaskSummary: () => ({
    data: {
      members: [{ userId: null, name: null, overdue: 2, today: 0, upcoming: 1 }],
      waitingCustomers: 4,
      stalledDeals: null,
    },
  }),
  useChangeTaskStatus: () => ({ mutate: vi.fn() }),
  useCreateTask: () => ({ mutate: createTask, isPending: false }),
}));

import TasksPage from "@/app/(dashboard)/tasks/page";

const lastCall = () => useTaskBoard.mock.calls.at(-1)?.slice(1);
const change = (label: string, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });

describe("TasksPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    can.mockReturnValue(true);
    useTaskBoard.mockReturnValue({
      data: {
        counts: { overdue: 2, today: 1, upcoming: 5 },
        items: [
          {
            id: "t-1",
            title: "Ligar para Maria",
            type: "CALL",
            priority: "HIGH",
            status: "PENDING",
            dueAt: "2026-12-10T15:00:00",
            contactId: "ct-1",
            contactName: "Maria Souza",
            assigneeName: "Ana",
            conversationId: "conv-1",
          },
        ],
      },
    });
  });

  it("abre nas minhas de hoje, com contadores e links da atividade", () => {
    render(<TasksPage />);
    expect(lastCall()).toEqual(["TODAY", { mine: true }]);
    expect(screen.getByRole("tab", { name: "Atrasadas (2)" })).toBeTruthy();
    expect(screen.getByRole("tab", { name: "Próximas (5)" })).toBeTruthy();
    expect(screen.getByText("Prazo: 10/12/2026, 15:00")).toBeTruthy();
    expect(screen.getByRole("link", { name: "Maria Souza" })).toBeTruthy();
    expect(screen.getByRole("link", { name: "Abrir conversa" }).getAttribute("href")).toBe(
      "/inbox?conversation=conv-1",
    );
  });

  it("filtra por pessoa, tipo e lista", () => {
    render(<TasksPage />);
    change("Responsável", BRUNO);
    change("Tipo", "CALL");
    fireEvent.mouseDown(screen.getByRole("tab", { name: "Atrasadas (2)" }));
    expect(lastCall()).toEqual(["OVERDUE", { assigneeId: BRUNO, type: "CALL" }]);
    change("Responsável", "all");
    expect(lastCall()).toEqual(["OVERDUE", { type: "CALL" }]);
  });

  it("visão do time esconde o que a pessoa não pode ver", () => {
    render(<TasksPage />);
    expect(screen.getByText("Clientes sem resposta")).toBeTruthy();
    expect(screen.queryByText(/Oportunidades paradas/)).toBeNull();
    expect(screen.getByText("Sem responsável")).toBeTruthy();
  });

  it("Criar e continuar limpa o título e mantém o diálogo; Criar fecha", async () => {
    createTask.mockImplementation((_data, options) => options.onSuccess());
    render(<TasksPage />);
    fireEvent.click(screen.getByRole("button", { name: "Nova atividade" }));
    change("Título", "Enviar proposta");
    fireEvent.click(screen.getByRole("button", { name: "Criar e continuar" }));
    await waitFor(() => expect(createTask).toHaveBeenCalledTimes(1));
    expect(createTask.mock.calls[0][0]).toMatchObject({
      title: "Enviar proposta",
      assigneeId: ME,
      type: "INTERNAL",
      dueAt: undefined,
    });
    await waitFor(() => expect(screen.getByLabelText("Título")).toHaveProperty("value", ""));

    change("Título", "Outra");
    fireEvent.click(screen.getByRole("button", { name: "Criar" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect(createTask).toHaveBeenCalledTimes(2);
  });

  it("sem permissão de criar, não mostra o botão", () => {
    can.mockReturnValue(false);
    render(<TasksPage />);
    expect(screen.queryByRole("button", { name: "Nova atividade" })).toBeNull();
  });
});
