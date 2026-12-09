import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent, within } from "@testing-library/react";
import type { Conversation } from "@/features/communication/omnichannel/types/omnichannel.types";

if (!Element.prototype.scrollIntoView) {
  Element.prototype.scrollIntoView = vi.fn();
}

function conv(id: string, over: Partial<Conversation>): Conversation {
  return {
    id,
    channelId: "ch-wa",
    contactId: null,
    externalPhone: `55119999900${id}`,
    status: "OPEN",
    mode: "AUTOMATIC",
    lastMessageAt: "2026-12-09T12:00:00Z",
    lastMessage: `mensagem ${id}`,
    unreadCount: 0,
    createdAt: "2026-12-09T11:00:00Z",
    ...over,
  };
}

const conversations = [
  conv("01", { mode: "HUMAN", contactName: "Maria Souza" }),
  conv("02", { mode: "HUMAN", unreadCount: 2 }),
  conv("03", { mode: "AUTOMATIC" }),
  conv("04", { status: "CLOSED" }),
  conv("05", { channelId: "ch-ig", mode: "HUMAN" }),
  conv("06", { mode: "HUMAN", externalPhone: "5511888887777" }),
];

vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useConversations: () => ({ data: { content: conversations } }),
  useConversation: () => ({ data: undefined, isLoading: false }),
  useChannels: () => ({
    data: [
      { id: "ch-wa", type: "WHATSAPP", name: "suporte" },
      { id: "ch-ig", type: "INSTAGRAM", name: "insta" },
    ],
  }),
  useIgnoredContacts: () => ({ data: [{ phone: "+55 11 88888-7777" }] }),
  useAddIgnoredContact: () => ({ mutate: vi.fn(), isPending: false }),
  useMarkRead: () => ({ mutate: vi.fn() }),
  useSendMessage: () => ({ mutate: vi.fn(), isPending: false }),
  useOmnichannelPermissions: () => ({
    canSend: true,
    canUpdate: true,
    canTakeover: true,
    canFollowUpRead: false,
    canFollowUpManage: false,
  }),
  useTakeoverConversation: () => ({ mutate: vi.fn(), isPending: false }),
  useReleaseConversation: () => ({ mutate: vi.fn(), isPending: false }),
  useConversationFollowUps: () => ({ data: undefined }),
  useCreateFollowUp: () => ({ mutate: vi.fn(), isPending: false }),
  useCancelFollowUp: () => ({ mutate: vi.fn(), isPending: false }),
  useNow: () => new Date("2026-12-09T12:10:00Z"),
}));

vi.mock("@/features/automation/ai/hooks/useAi", () => ({
  useSuggestReply: () => ({ mutate: vi.fn(), isPending: false }),
  useAiPermissions: () => ({ canSuggest: false }),
}));

import InboxPage from "@/app/(dashboard)/inbox/page";

const listed = () => screen.queryAllByText(/^mensagem \d+$/).map((el) => el.textContent);

describe("Inbox (layout ClickMassa)", () => {
  it("resume e conta as abas sem ignorados nem outro canal", () => {
    render(<InboxPage />);

    expect(screen.getByTestId("inbox-summary").textContent).toBe(
      "2 com você · 1 na fila · 1 com a IA",
    );
    expect(screen.getByRole("tab", { name: /Meus/ }).textContent).toBe("Meus2");
    expect(screen.getByRole("tab", { name: /Resolvidos/ }).textContent).toBe("Resolvidos1");
    expect(listed()).toEqual(["mensagem 01", "mensagem 02"]);
  });

  it("filtra pelas abas", () => {
    render(<InboxPage />);

    fireEvent.mouseDown(screen.getByRole("tab", { name: /Pendentes/ }));
    expect(listed()).toEqual(["mensagem 02"]);

    fireEvent.mouseDown(screen.getByRole("tab", { name: /Com a IA/ }));
    expect(listed()).toEqual(["mensagem 03"]);

    fireEvent.mouseDown(screen.getByRole("tab", { name: /Adiadas/ }));
    expect(listed()).toEqual([]);
    expect(screen.getByText("Tudo limpo por aqui")).toBeTruthy();
  });

  it("busca por nome e por telefone", () => {
    render(<InboxPage />);
    const search = screen.getByLabelText("Buscar conversas por nome ou telefone");

    fireEvent.change(search, { target: { value: "maria" } });
    expect(listed()).toEqual(["mensagem 01"]);

    fireEvent.change(search, { target: { value: "9999 0002" } });
    expect(listed()).toEqual(["mensagem 02"]);

    fireEvent.change(search, { target: { value: "zzz" } });
    expect(screen.getByText("Nenhuma conversa encontrada")).toBeTruthy();
  });

  it("troca para o Instagram", () => {
    render(<InboxPage />);

    fireEvent.click(
      within(screen.getByRole("group", { name: "Canal" })).getByRole("button", {
        name: "Instagram",
      }),
    );
    expect(listed()).toEqual(["mensagem 05"]);
  });
});
