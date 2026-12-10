import { beforeEach, describe, expect, it, vi } from "vitest";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import TeamChatPage from "@/app/(dashboard)/team-chat/page";
import type { TeamChat, TeamMessage } from "@/features/communication/teamchat/types/teamChat.types";

const service = vi.hoisted(() => ({
  list: vi.fn(),
  people: vi.fn(),
  create: vi.fn(),
  rename: vi.fn(),
  messages: vi.fn(),
  send: vi.fn(),
  markRead: vi.fn(),
  addMembers: vi.fn(),
  removeMember: vi.fn(),
}));
const auth = vi.hoisted(() => ({ allowed: true }));
vi.mock("@/features/communication/teamchat/services/teamChat.service", () => ({
  TeamChatService: service,
}));
vi.mock("@/lib/realtimeClient", () => ({ listenRealtime: () => vi.fn() }));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { id: "ana", companyId: "c1" } }),
}));
vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can: () => auth.allowed }),
}));
vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useOmnichannelPermissions: () => ({ canSend: false, canTakeover: false }),
}));

const person = (id: string, name: string) => ({ id, name, presence: "ONLINE" as const });
const ana = person("ana", "Ana");
const bruno = person("bruno", "Bruno");
const carla = person("carla", "Carla");
const chat = (over: Partial<TeamChat>): TeamChat => ({
  id: "d1",
  kind: "DIRECT",
  name: "Bruno",
  members: [ana, bruno],
  canRemove: false,
  lastMessage: "Oi",
  lastAuthorName: "Bruno",
  lastMessageAt: "2026-12-10T10:00:00",
  unread: 0,
  ...over,
});
const message = (seq: number, over: Partial<TeamMessage> = {}): TeamMessage => ({
  id: `m${seq}`,
  seq,
  authorId: "bruno",
  authorName: "Bruno",
  body: `texto ${seq}`,
  createdAt: "2026-12-10T10:00:00",
  ...over,
});
const group = chat({
  id: "g1",
  kind: "GROUP",
  name: "Recepção",
  canRemove: true,
  unread: 2,
  lastAuthorName: "Carla",
});

const open = () =>
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <TeamChatPage />
    </QueryClientProvider>,
  );

describe("Chat interno", () => {
  beforeEach(() => {
    auth.allowed = true;
    Object.values(service).forEach((fn) => fn.mockReset().mockResolvedValue(undefined));
    service.list.mockResolvedValue([group, chat({})]);
    service.people.mockResolvedValue([bruno, carla]);
    service.messages.mockResolvedValue([message(1), message(2)]);
  });

  it("filtra não lidas e grupos", async () => {
    open();
    expect(await screen.findByRole("button", { name: /Bruno/ })).toBeTruthy();
    fireEvent.mouseDown(screen.getByRole("tab", { name: "Não lidas" }));
    expect(screen.queryByRole("button", { name: /^Conectado Bruno/ })).toBeNull();
    expect(screen.getByRole("button", { name: /Recepção/ })).toBeTruthy();
  });

  it("abrir marca como lida até a última mensagem mostrada", async () => {
    open();
    fireEvent.click(await screen.findByRole("button", { name: /Recepção/ }));
    expect(await screen.findByText("texto 2")).toBeTruthy();
    await waitFor(() => expect(service.markRead).toHaveBeenCalledWith("g1", 2));
  });

  it("Enter envia, Shift+Enter não, e a falha mantém o texto", async () => {
    open();
    fireEvent.click(await screen.findByRole("button", { name: /Bruno/ }));
    const input = (await screen.findByLabelText("Escreva para a equipe…")) as HTMLTextAreaElement;
    fireEvent.change(input, { target: { value: " Tudo certo " } });
    fireEvent.keyDown(input, { key: "Enter", shiftKey: true });
    expect(service.send).not.toHaveBeenCalled();
    service.send.mockRejectedValueOnce(new Error("sem rede"));
    fireEvent.keyDown(input, { key: "Enter" });
    await waitFor(() => expect(service.send).toHaveBeenCalledWith("d1", "Tudo certo"));
    expect(input.value).toBe(" Tudo certo ");
    await waitFor(() =>
      expect((screen.getByLabelText("Enviar mensagem") as HTMLButtonElement).disabled).toBe(false),
    );
    fireEvent.keyDown(input, { key: "Enter" });
    await waitFor(() => expect(input.value).toBe(""));
  });

  it("uma pessoa abre conversa direta; duas formam grupo com nome", async () => {
    service.create.mockResolvedValue({ id: "g1" });
    open();
    fireEvent.click(screen.getByRole("button", { name: "Nova conversa" }));
    fireEvent.click(await screen.findByLabelText(/Bruno/));
    expect(screen.getByRole("button", { name: "Abrir conversa" })).toBeTruthy();
    fireEvent.click(screen.getByLabelText(/Carla/));
    const create = screen.getByRole("button", { name: "Criar grupo" }) as HTMLButtonElement;
    expect(create.disabled).toBe(true);
    fireEvent.change(screen.getByLabelText("Nome do grupo"), { target: { value: "Vendas" } });
    fireEvent.click(create);
    await waitFor(() =>
      expect(service.create).toHaveBeenCalledWith({
        kind: "GROUP",
        name: "Vendas",
        userIds: ["bruno", "carla"],
      }),
    );
    // A conversa criada abre em seguida.
    expect(await screen.findByText("texto 2")).toBeTruthy();
  });

  it("quem pode tira pessoas do grupo", async () => {
    open();
    fireEvent.click(await screen.findByRole("button", { name: /Recepção/ }));
    fireEvent.click(await screen.findByRole("button", { name: "Grupo" }));
    fireEvent.click(screen.getByRole("button", { name: "Remover Bruno" }));
    await waitFor(() => expect(service.removeMember).toHaveBeenCalledWith("g1", "bruno"));
  });

  it("sem permissão não busca nada", () => {
    auth.allowed = false;
    open();
    expect(screen.getByText("Você não tem acesso ao chat interno.")).toBeTruthy();
    expect(service.list).not.toHaveBeenCalled();
  });
});
