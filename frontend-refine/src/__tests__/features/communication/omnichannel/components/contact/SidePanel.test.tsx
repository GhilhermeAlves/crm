import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { SidePanel } from "@/features/communication/omnichannel/components/contact/SidePanel";
import type { ConversationDetail } from "@/features/communication/omnichannel/types/omnichannel.types";

const { canMock, customer360, createTask, createDeal, ok, ticket } = vi.hoisted(() => ({
  canMock: vi.fn(),
  customer360: vi.fn(),
  createTask: vi.fn(),
  createDeal: vi.fn(),
  ok: (data: unknown) => ({ isLoading: false, isError: false, refetch: () => null, data }),
  ticket: (over: object) => ({
    openedAt: "2026-12-01T10:00:00",
    closedAt: null,
    closeReason: null,
    closeNote: null,
    closedByName: null,
    firstRespondedAt: null,
    firstLevel: 0,
    resolutionLevel: 0,
    ...over,
  }),
}));

vi.mock("@tanstack/react-query", async (original) => ({
  ...(await original<typeof import("@tanstack/react-query")>()),
  useQueryClient: () => ({ invalidateQueries: vi.fn() }),
}));
vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can: canMock }),
}));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { companyId: "co-1" } }),
}));
vi.mock("@/features/identity/auth/hooks/useCompanyId", () => ({ useCompanyId: () => "co-1" }));
vi.mock("@/features/masterdata/contacts/hooks/useContacts", () => ({
  useContacts: () => ok([]),
  useContact: (_companyId: string, id: string) =>
    ok({
      id,
      phone: null,
      email: "maria@exemplo.com",
      birthDate: "1990-05-20",
      referralSource: "Instagram",
    }),
  useCustomer360: customer360,
  useContactProfile: () =>
    ok({
      tags: [{ id: "g-1", name: "VIP", color: "#000" }],
      consent: "DENIED",
      companyName: "Padaria Central",
      jobTitle: "Gerente",
    }),
  useContactTags: () => ok([]),
  useSetContactTags: () => ({ mutate: vi.fn(), isPending: false }),
}));
vi.mock("@/features/sales/tasks/hooks/useTasks", () => ({
  useCreateTask: () => ({ mutate: createTask, isPending: false }),
  useTaskAssignees: () => ok([]),
}));
vi.mock("@/features/sales/pipeline/hooks/usePipelines", () => ({
  usePipelines: () => ok([{ id: "p-1", name: "Vendas", active: true }]),
}));
vi.mock("@/features/sales/pipeline/hooks/useOpportunities", () => ({
  useCreateOpportunity: () => ({ mutate: createDeal, isPending: false }),
}));
vi.mock("@/features/clinical/patients/hooks/usePatient", () => ({
  useContactFiles: () =>
    ok([{ id: "f-1", fileName: "exame.pdf", sizeBytes: 2048, createdAt: "2026-12-01T10:00:00" }]),
  useUploadContactFile: () => ({ mutate: vi.fn(), isPending: false }),
  useRequestFileDownload: () => ({ mutate: vi.fn(), isPending: false }),
}));
vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useNow: () => new Date("2026-12-10T10:00:00-03:00"),
  useConversationTickets: () =>
    ok([
      ticket({ id: "t-2", number: 20260002 }),
      ticket({
        id: "t-1",
        number: 20260001,
        closedAt: "2026-12-01T11:00:00",
        closeReason: "Agendou",
        closedByName: "Ana",
        firstLevel: 2,
      }),
    ]),
  useConversationEvents: () => ok([]),
}));

const CONTACT_ID = "11111111-1111-4111-8111-111111111111";

const conversation = (over: Partial<ConversationDetail> = {}) =>
  ({
    id: "conv-1",
    contactId: CONTACT_ID,
    contactName: "Maria Souza",
    contactAvatarUrl: null,
    externalPhone: "5511999998888",
    status: "OPEN",
    queueName: "Recepção",
    assigneeName: null,
    snoozedUntil: null,
    isGroup: false,
    ...over,
  }) as ConversationDetail;

const tabNames = () => screen.getAllByRole("tab").map((tab) => tab.getAttribute("aria-label"));
const openTab = (name: string) => fireEvent.mouseDown(screen.getByRole("tab", { name }));
const click = (name: string) => fireEvent.click(screen.getByRole("button", { name }));
const type = (label: string, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });

describe("SidePanel", () => {
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
    canMock.mockReturnValue(true);
    customer360.mockReturnValue(
      ok({
        opportunities: [],
        openOpportunities: 0,
        openValue: 0,
        tasks: [],
        timeline: [
          {
            id: "e-1",
            type: "ACTIVITY",
            title: "Ligação de retorno",
            description: null,
            occurredAt: "2026-12-01T10:00:00",
          },
        ],
      }),
    );
  });

  it("abre no cliente, com dados, histórico e link do cadastro, e recolhe", () => {
    const onClose = vi.fn();
    render(<SidePanel conversation={conversation()} onClose={onClose} />);
    expect(screen.getByText("maria@exemplo.com")).toBeTruthy();
    expect(screen.getByText("20/05/1990")).toBeTruthy();
    expect(screen.getByText("Como conheceu")).toBeTruthy();
    expect(screen.getByText("Instagram")).toBeTruthy();
    expect(screen.getByText("Padaria Central")).toBeTruthy();
    expect(screen.getByText("Gerente")).toBeTruthy();
    expect(screen.getByText("Não autorizou")).toBeTruthy();
    expect(screen.getByText("VIP")).toBeTruthy();
    expect(screen.queryByText("Convênio")).toBeNull();
    expect(screen.getByText("Ligação de retorno")).toBeTruthy();
    expect(screen.getByRole("link", { name: "Abrir cadastro" }).getAttribute("href")).toBe(
      `/contacts/${CONTACT_ID}`,
    );
    click("Recolher painel do cliente");
    expect(onClose).toHaveBeenCalled();
  });

  it.each([
    ["conversa sem cliente", { contactId: null }, "Nenhum cliente vinculado a esta conversa."],
    ["grupo", { isGroup: true }, "Conversa de grupo: não há um cliente vinculado."],
  ])("%s: só as abas da conversa", (_name, over, text) => {
    render(<SidePanel conversation={conversation(over)} />);
    expect(screen.getByText(text)).toBeTruthy();
    expect(tabNames()).toEqual(["Cliente", "Protocolo", "IA", "Registro de ações"]);
    expect(customer360).not.toHaveBeenCalled();
  });

  it("sem permissão de contatos, não busca nada do cliente", () => {
    canMock.mockImplementation((p: string) => p !== "contact:read");
    render(<SidePanel conversation={conversation()} />);
    expect(screen.getByText(/não tem permissão/)).toBeTruthy();
    expect(tabNames()).toEqual(["Cliente", "Protocolo", "IA", "Registro de ações"]);
    expect(customer360).not.toHaveBeenCalled();
    expect(screen.queryByRole("link")).toBeNull();
  });

  it("cada aba respeita a própria permissão", () => {
    localStorage.setItem("inbox:side-panel-tab", JSON.stringify("deal"));
    canMock.mockImplementation((p: string) => p === "contact:read" || p === "task:read");
    render(<SidePanel conversation={conversation()} />);
    expect(tabNames()).toEqual([
      "Cliente",
      "Protocolo",
      "Pendências",
      "Arquivos",
      "Registro de ações",
    ]);
    // A aba salva deixou de ser permitida: volta para o cliente.
    expect(screen.getByRole("heading", { name: "Cliente" })).toBeTruthy();
  });

  it("erro em uma aba não derruba as outras", () => {
    customer360.mockReturnValue({ ...ok(undefined), isError: true });
    render(<SidePanel conversation={conversation()} />);
    openTab("Negócio");
    expect(screen.getByRole("alert").textContent).toContain("Não foi possível carregar esta aba.");
    openTab("Arquivos");
    expect(screen.getByText("exame.pdf")).toBeTruthy();
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("separa o protocolo em andamento dos anteriores", () => {
    render(<SidePanel conversation={conversation()} />);
    openTab("Protocolo");
    const previous = screen.getByRole("region", { name: "Protocolos anteriores" });
    expect(previous.textContent).toContain("Protocolo 20260001");
    expect(previous.textContent).toContain("Agendou");
    expect(previous.textContent).toContain("Fora do prazo");
    expect(previous.textContent).not.toContain("20260002");
    expect(screen.getByText(/Protocolo 20260002/)).toBeTruthy();
    expect(screen.getByText("Recepção")).toBeTruthy();
  });

  it("cria atividade já ligada ao cliente", async () => {
    render(<SidePanel conversation={conversation()} />);
    openTab("Pendências");
    click("Nova atividade");
    type("Título", "Ligar amanhã");
    click("Criar");
    await waitFor(() => expect(createTask).toHaveBeenCalled());
    expect(createTask.mock.calls[0][0]).toMatchObject({
      title: "Ligar amanhã",
      contactId: CONTACT_ID,
      conversationId: "conv-1",
    });
  });

  it("cria oportunidade já ligada ao cliente, sem perguntar o contato", async () => {
    render(<SidePanel conversation={conversation()} />);
    openTab("Negócio");
    click("Nova oportunidade");
    expect(screen.queryByText("Contato *")).toBeNull();
    type("Título *", "Implante");
    type("Valor (R$) *", "1500");
    click("Criar Oportunidade");
    await waitFor(() => expect(createDeal).toHaveBeenCalled());
    expect(createDeal.mock.calls[0][0]).toMatchObject({ title: "Implante", contactId: CONTACT_ID });
  });
});
