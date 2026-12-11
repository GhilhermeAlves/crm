import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { QueuesCard } from "@/features/communication/omnichannel/components/QueuesCard";

const { createMock, renameMock, deleteMock } = vi.hoisted(() => ({
  createMock: vi.fn(),
  renameMock: vi.fn(),
  deleteMock: vi.fn(),
}));

vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useQueues: () => ({
    data: [{ id: "q-1", name: "Comercial", openConversations: 3 }],
    isLoading: false,
  }),
  useCreateQueue: () => ({ mutate: createMock, isPending: false }),
  useRenameQueue: () => ({ mutate: renameMock, isPending: false }),
  useDeleteQueue: () => ({ mutate: deleteMock, isPending: false }),
}));

describe("QueuesCard", () => {
  beforeEach(() => {
    createMock.mockReset();
    renameMock.mockReset();
    deleteMock.mockReset();
  });

  it("lista as filas com as conversas abertas", () => {
    render(<QueuesCard canEdit />);
    expect(screen.getByText("Comercial")).toBeTruthy();
    expect(screen.getByText("3 conversa(s) aberta(s)")).toBeTruthy();
  });

  it("cria uma fila", () => {
    render(<QueuesCard canEdit />);
    fireEvent.change(screen.getByLabelText("Nome do novo setor"), {
      target: { value: " Suporte " },
    });
    fireEvent.click(screen.getByRole("button", { name: /Adicionar/ }));
    expect(createMock.mock.calls[0][0]).toBe("Suporte");
  });

  it("renomeia uma fila", () => {
    render(<QueuesCard canEdit />);
    fireEvent.click(screen.getByRole("button", { name: "Renomear Comercial" }));
    fireEvent.change(screen.getByLabelText("Novo nome do setor"), { target: { value: "Vendas" } });
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    expect(renameMock.mock.calls[0][0]).toEqual({ id: "q-1", name: "Vendas" });
  });

  it("pede confirmação antes de remover", () => {
    render(<QueuesCard canEdit />);
    fireEvent.click(screen.getByRole("button", { name: "Remover Comercial" }));
    expect(screen.getByText("Remover setor?")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Remover" }));
    expect(deleteMock.mock.calls[0][0]).toBe("q-1");
  });

  it("sem permissão só lista", () => {
    render(<QueuesCard canEdit={false} />);
    expect(screen.queryByLabelText("Nome do novo setor")).toBeNull();
    expect(screen.queryByRole("button", { name: "Remover Comercial" })).toBeNull();
  });
});
