import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { CompanyInvitationLanding } from "@/features/identity/company-invitations/components/CompanyInvitationLanding";

const { preview, register, accept, login, fetchCep, forgot, requestModule, updatePassword, me } =
  vi.hoisted(() => ({
    forgot: vi.fn(),
    preview: vi.fn(),
    register: vi.fn(),
    accept: vi.fn(),
    login: vi.fn(),
    fetchCep: vi.fn(),
    requestModule: vi.fn(),
    updatePassword: vi.fn(),
    me: vi.fn(),
  }));

vi.mock("@/features/identity/company-invitations/service", () => ({
  CompanyInvitationService: {
    preview,
    register,
    accept,
    requestModule,
    updatePassword,
    downloadDocument: vi.fn(),
  },
}));
vi.mock("@/features/identity/tenants/services/cep.service", () => ({
  fetchAddressByCep: fetchCep,
}));
vi.mock("@/lib/gateway-auth", () => ({ loginWithGateway: login, logoutWithGateway: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock("@/features/identity/auth/hooks/useAuthMutations", () => ({
  useMe: () => me(),
  useForgotPassword: () => ({
    isPending: false,
    mutate: (data: unknown, options?: { onSettled?: () => void }) => {
      forgot(data);
      options?.onSettled?.();
    },
  }),
}));

const PENDING = {
  email: "dono@clinica.com",
  inviteeName: "Dono",
  segment: "DENTAL",
  plan: "STARTER",
  maxUsers: 3,
  status: "PENDING",
  expiresAt: "2099-01-01T00:00:00",
  hasAccount: false,
  company: null,
  enabledModules: ["AGENDA", "PATIENTS"],
  modulePrices: { FINANCE: 9990 },
  planMonthlyPriceCents: 19900,
  supportEmail: "suporte@pg.com",
  passwordUpdated: false,
  documents: [],
};

function renderLanding() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <CompanyInvitationLanding token="tok" />
    </QueryClientProvider>,
  );
}

const fill = (label: string, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
const next = () => fireEvent.click(screen.getByRole("button", { name: "Continuar" }));

async function passAccess() {
  await screen.findByText("Convite para criar sua empresa");
  fill("Senha", "Senha@1234");
  fill("Confirmar senha", "Senha@1234");
  next();
}

function fillRegistration() {
  fill("Razão social", "Clínica Sorriso Ltda");
  fill("Nome fantasia", "Clínica Sorriso");
  fill("Telefone", "11999990000");
}

function fillAddress() {
  fill("CEP", "01001000");
  fill("Rua", "Rua A");
  fill("Número", "10");
  fill("Bairro", "Centro");
  fill("Cidade", "São Paulo");
  fill("Estado (UF)", "SP");
}

describe("CompanyInvitationLanding (etapas)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchCep.mockResolvedValue(null);
    me.mockReturnValue({ isLoading: false, data: null });
  });

  it("conta nova: cria a senha, passa pelas etapas e cria conta e empresa", async () => {
    preview.mockResolvedValue(PENDING);
    register.mockResolvedValue({});
    renderLanding();

    await passAccess();
    fillRegistration();
    next();
    expect(await screen.findByText("Módulos incluídos no seu plano")).toBeTruthy();
    next();
    expect(screen.getByText("Seu plano")).toBeTruthy();
    expect(screen.getByText(/R\$\s?199,00\/mês/)).toBeTruthy();
    expect(screen.getAllByRole("link", { name: "suporte@pg.com" }).length).toBeGreaterThan(0);
    // Etapa já passada no topo volta direto para ela.
    fireEvent.click(screen.getByRole("button", { name: /Cadastro/ }));
    expect(screen.getByText("Dados da empresa")).toBeTruthy();
    next();
    next();
    next();
    fillAddress();
    next();
    fireEvent.click(screen.getByRole("button", { name: "Criar conta e empresa" }));

    await waitFor(() => expect(register).toHaveBeenCalled());
    const body = register.mock.calls[0][0];
    expect(body.token).toBe("tok");
    expect(body.name).toBe("Dono");
    expect(body.company.email).toBe("dono@clinica.com");
    expect(body.company.tradingName).toBe("Clínica Sorriso");
    expect(body.company.addressCity).toBe("São Paulo");
    await waitFor(() => expect(login).toHaveBeenCalled());
  });

  it("não avança sem senha válida", async () => {
    preview.mockResolvedValue(PENDING);
    renderLanding();

    await screen.findByText("Convite para criar sua empresa");
    fill("Senha", "curta");
    next();

    expect(await screen.findByRole("alert")).toBeTruthy();
    expect(screen.queryByLabelText("Razão social")).toBeNull();
  });

  it("não avança do cadastro sem os dados obrigatórios", async () => {
    preview.mockResolvedValue(PENDING);
    renderLanding();

    await passAccess();
    next();

    expect(await screen.findByRole("alert")).toBeTruthy();
    expect(screen.getByLabelText("Razão social")).toBeTruthy();
  });

  it("vitrine: mostra o valor do módulo e pede a inclusão por e-mail a quem convidou", async () => {
    preview.mockResolvedValue(PENDING);
    requestModule.mockResolvedValue({ sent: true, supportEmail: "suporte@pg.com" });
    renderLanding();

    await passAccess();
    fillRegistration();
    next();
    expect(await screen.findByText("Conheça outros módulos")).toBeTruthy();
    expect(screen.getAllByText(/R\$\s?99,90\/mês/).length).toBe(1);
    expect(screen.getAllByText("Sob consulta").length).toBeGreaterThan(0);
    const button = screen.getAllByRole("button", { name: /^Solicitar / })[0];
    fireEvent.click(button);

    await waitFor(() => expect(requestModule).toHaveBeenCalled());
    expect(requestModule.mock.calls[0][0]).toBe("tok");
    expect(await screen.findByText("Pedido enviado para suporte@pg.com.")).toBeTruthy();
  });

  it("busca o endereço ao digitar o 8º número do CEP", async () => {
    preview.mockResolvedValue(PENDING);
    fetchCep.mockResolvedValue({
      street: "Praça da Sé",
      complement: "lado ímpar",
      neighborhood: "Sé",
      city: "São Paulo",
      state: "SP",
    });
    renderLanding();

    await passAccess();
    fillRegistration();
    next();
    next();
    next();
    fill("Número", "10");
    fill("CEP", "0100100");
    expect(fetchCep).not.toHaveBeenCalled();
    fill("CEP", "01001000");

    await waitFor(() =>
      expect((screen.getByLabelText("Rua") as HTMLInputElement).value).toBe("Praça da Sé"),
    );
    expect((screen.getByLabelText("CEP") as HTMLInputElement).value).toBe("01001-000");
    expect((screen.getByLabelText("Número") as HTMLInputElement).value).toBe("10");
  });

  it("abre com os dados adiantados e lista os documentos de quem convidou", async () => {
    preview.mockResolvedValue({
      ...PENDING,
      company: { legalName: "Ana Souza", tradingName: "Ana Estética", phone: "11999990000" },
      documents: [
        {
          id: "d1",
          fileName: "contrato.pdf",
          contentType: "application/pdf",
          sizeBytes: 2048,
          createdAt: "2026-12-19T10:00:00",
        },
      ],
    });
    renderLanding();

    await passAccess();
    expect((screen.getByLabelText("Nome fantasia") as HTMLInputElement).value).toBe("Ana Estética");
    expect(screen.getByText("contrato.pdf")).toBeTruthy();
    expect(screen.getByRole("button", { name: "Baixar contrato.pdf" })).toBeTruthy();
  });

  it("conta existente sem login: entra ou recebe o link de redefinição por e-mail", async () => {
    preview.mockResolvedValue({ ...PENDING, hasAccount: true });
    renderLanding();

    await screen.findByText("Este e-mail já tem conta. Entre com ela para criar a empresa.");
    expect(screen.queryByLabelText("Senha")).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "Esqueci minha senha" }));

    expect(forgot).toHaveBeenCalledWith({ email: "dono@clinica.com" });
    expect((await screen.findByRole("status")).textContent).toContain("dono@clinica.com");
  });

  it("conta existente logada: obriga a definir nova senha antes de seguir", async () => {
    preview.mockResolvedValue({ ...PENDING, hasAccount: true });
    me.mockReturnValue({ isLoading: false, data: { email: "dono@clinica.com" } });
    updatePassword.mockResolvedValue(undefined);
    renderLanding();

    expect(await screen.findByText("Defina uma nova senha")).toBeTruthy();
    fill("Senha", "Nova@12345");
    fill("Confirmar senha", "Nova@12345");
    fireEvent.click(screen.getByRole("button", { name: "Salvar nova senha" }));

    await waitFor(() => expect(updatePassword).toHaveBeenCalledWith("tok", "Nova@12345"));
    expect(await screen.findByLabelText("Razão social")).toBeTruthy();
  });

  it("conta existente com senha já trocada: aceita o convite sem criar conta", async () => {
    preview.mockResolvedValue({ ...PENDING, hasAccount: true, passwordUpdated: true });
    me.mockReturnValue({ isLoading: false, data: { email: "dono@clinica.com" } });
    accept.mockResolvedValue({});
    renderLanding();

    fireEvent.click(await screen.findByRole("button", { name: "Continuar" }));
    fillRegistration();
    next();
    next();
    next();
    fillAddress();
    next();
    fireEvent.click(screen.getByRole("button", { name: "Criar empresa" }));

    await waitFor(() => expect(accept).toHaveBeenCalled());
    expect(register).not.toHaveBeenCalled();
  });

  it("explica quando o convite já foi usado", async () => {
    preview.mockResolvedValue({ ...PENDING, status: "ACCEPTED" });
    renderLanding();

    expect(await screen.findByText("Este convite já foi utilizado.")).toBeTruthy();
  });
});
