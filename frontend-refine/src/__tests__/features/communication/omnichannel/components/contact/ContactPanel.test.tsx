import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { ContactPanel } from "@/features/communication/omnichannel/components/contact/ContactPanel";
import type { ConversationDetail } from "@/features/communication/omnichannel/types/omnichannel.types";

const { canMock, useContactMock } = vi.hoisted(() => ({
  canMock: vi.fn(),
  useContactMock: vi.fn(),
}));

vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can: canMock }),
}));
vi.mock("@/features/identity/auth/hooks/useCompanyId", () => ({ useCompanyId: () => "co-1" }));
vi.mock("@/features/masterdata/contacts/hooks/useContacts", () => ({
  useContact: (companyId: string, contactId: string | null) => {
    useContactMock(companyId, contactId);
    return {
      isLoading: false,
      data: contactId
        ? { id: contactId, phone: null, email: "maria@exemplo.com", birthDate: "1990-05-20" }
        : undefined,
    };
  },
  useCustomer360: (_companyId: string, contactId: string | null) => ({
    isLoading: false,
    data: contactId
      ? {
          timeline: [
            {
              id: "e-1",
              type: "ACTIVITY",
              title: "Ligação de retorno",
              description: null,
              occurredAt: "2026-12-01T10:00:00",
            },
          ],
        }
      : undefined,
  }),
}));

const conversation = (over: Partial<ConversationDetail> = {}) =>
  ({
    id: "conv-1",
    contactId: "ct-1",
    contactName: "Maria Souza",
    contactAvatarUrl: null,
    externalPhone: "5511999998888",
    isGroup: false,
    ...over,
  }) as ConversationDetail;

describe("ContactPanel", () => {
  beforeEach(() => {
    canMock.mockReturnValue(true);
    useContactMock.mockReset();
  });

  it("mostra dados, histórico e link do cadastro, e recolhe", () => {
    const onClose = vi.fn();
    render(<ContactPanel conversation={conversation()} onClose={onClose} />);

    expect(screen.getByText("maria@exemplo.com")).toBeTruthy();
    expect(screen.getByText("20/05/1990")).toBeTruthy();
    expect(screen.queryByText("Convênio")).toBeNull();
    expect(screen.getByText("Ligação de retorno")).toBeTruthy();
    expect(screen.getByRole("link", { name: /Abrir cadastro/ }).getAttribute("href")).toBe(
      "/contacts/ct-1",
    );

    fireEvent.click(screen.getByRole("button", { name: "Recolher painel do cliente" }));
    expect(onClose).toHaveBeenCalled();
  });

  it("avisa quando não há contato vinculado", () => {
    render(<ContactPanel conversation={conversation({ contactId: null })} />);
    expect(screen.getByText("Nenhum cliente vinculado a esta conversa.")).toBeTruthy();
  });

  it("sem permissão não busca os dados do contato", () => {
    canMock.mockReturnValue(false);
    render(<ContactPanel conversation={conversation()} />);
    expect(useContactMock).toHaveBeenCalledWith("co-1", null);
    expect(screen.getByText(/não tem permissão/)).toBeTruthy();
    expect(screen.queryByRole("link")).toBeNull();
  });
});
