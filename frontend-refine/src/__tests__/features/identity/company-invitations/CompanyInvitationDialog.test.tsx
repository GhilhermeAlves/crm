import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { CompanyInvitationDialog } from "@/features/identity/company-invitations/components/CompanyInvitationDialog";

const { readDocument, fetchCep, create, uploadDocument, whatsAppAvailable } = vi.hoisted(() => ({
  readDocument: vi.fn(),
  fetchCep: vi.fn(),
  create: vi.fn(),
  uploadDocument: vi.fn(),
  whatsAppAvailable: vi.fn(),
}));

vi.mock("@/features/identity/company-invitations/service", () => ({
  CompanyInvitationService: {
    readDocument,
    create,
    uploadDocument,
    whatsAppAvailable,
    list: vi.fn(),
  },
}));
vi.mock("@/features/identity/tenants/services/cep.service", () => ({
  fetchAddressByCep: fetchCep,
}));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: null, roles: ["SUPER_ADMIN"] }),
}));
vi.mock("@/features/masterdata/company/mail/useCompanyMailStatus", () => ({
  useCompanyMailStatus: () => ({ data: true }),
  MailNotConfiguredNotice: () => null,
}));

function openDialog() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <CompanyInvitationDialog />
    </QueryClientProvider>,
  );
  fireEvent.click(screen.getByRole("button", { name: /Convidar empresa/ }));
}

const next = () => fireEvent.click(screen.getByRole("button", { name: "Continuar" }));

/** Responsável → Módulos → Plano → Documentos. */
function goToDocuments() {
  fireEvent.change(screen.getByLabelText("E-mail do convidado"), {
    target: { value: "dono@empresa.com" },
  });
  next();
  next();
  next();
}

const valueOf = (label: string) => (screen.getByLabelText(label) as HTMLInputElement).value;

function upload() {
  const file = new File(["%PDF-1.4"], "cartao.pdf", { type: "application/pdf" });
  fireEvent.change(screen.getByLabelText("Documento em PDF"), { target: { files: [file] } });
  return file;
}

describe("CompanyInvitationDialog — leitura do documento", () => {
  beforeEach(() => {
    readDocument.mockReset();
    fetchCep.mockReset();
    fetchCep.mockResolvedValue(null);
  });

  it("preenche os dados da empresa com o cartão CNPJ", async () => {
    readDocument.mockResolvedValue({
      documentType: "CNPJ_CARD",
      company: {
        legalName: "EMPRESA TESTE LTDA",
        tradingName: "SANDBOX",
        cnpj: "00.000.000/0001-91",
        addressZipCode: "00000-000",
        addressCity: "UBERLANDIA",
        addressState: "MG",
      },
    });
    openDialog();
    goToDocuments();

    const file = upload();

    expect(await screen.findByText(/Cartão CNPJ lido: 6 campos preenchidos/)).toBeTruthy();
    expect(readDocument).toHaveBeenCalledWith(file);
    expect(valueOf("Razão social")).toBe("EMPRESA TESTE LTDA");
    expect(valueOf("Nome fantasia")).toBe("SANDBOX");
    expect(valueOf("CNPJ ou CPF")).toBe("00.000.000/0001-91");
    expect(valueOf("Cidade")).toBe("UBERLANDIA");
    expect(fetchCep).not.toHaveBeenCalled();
  });

  it("mostra o motivo quando o PDF não pode ser lido", async () => {
    readDocument.mockRejectedValue({
      response: { status: 422, data: { message: "Não consegui ler este PDF." } },
    });
    openDialog();
    goToDocuments();

    upload();

    expect(await screen.findByRole("alert")).toHaveProperty(
      "textContent",
      "Não consegui ler este PDF.",
    );
  });

  it("busca o endereço ao digitar o CEP", async () => {
    fetchCep.mockResolvedValue({
      street: "Praça da Sé",
      complement: "",
      neighborhood: "Sé",
      city: "São Paulo",
      state: "SP",
    });
    openDialog();
    goToDocuments();
    fireEvent.click(screen.getByText("Adiantar dados da empresa (opcional)"));

    fireEvent.change(screen.getByLabelText("CEP"), { target: { value: "01001000" } });

    await waitFor(() => expect(valueOf("Rua")).toBe("Praça da Sé"));
    expect(valueOf("CEP")).toBe("01001-000");
    expect(valueOf("Estado (UF)")).toBe("SP");
  });
});

describe("CompanyInvitationDialog — etapas", () => {
  beforeEach(() => {
    create.mockReset();
    uploadDocument.mockReset();
    whatsAppAvailable.mockReset();
    whatsAppAvailable.mockResolvedValue(false);
  });

  it("módulos vêm antes do plano e o plano segue os módulos marcados", () => {
    openDialog();
    fireEvent.change(screen.getByLabelText("E-mail do convidado"), {
      target: { value: "dono@empresa.com" },
    });
    next();
    expect(screen.getByText("Módulos habilitados")).toBeTruthy();
    fireEvent.click(screen.getByLabelText("Agente de IA"));
    next();

    expect(screen.getByTestId("company-invite-plan").textContent).toBe("Business");
    expect(valueOf("Usuários")).toBe("15");
  });

  it("as etapas já passadas no topo voltam direto para elas", () => {
    openDialog();
    fireEvent.change(screen.getByLabelText("E-mail do convidado"), {
      target: { value: "dono@empresa.com" },
    });
    next();
    next();
    fireEvent.click(screen.getByRole("button", { name: "1. Responsável" }));

    expect(valueOf("E-mail do convidado")).toBe("dono@empresa.com");
  });

  it("com WhatsApp conectado, manda o link pelo número do convidado", async () => {
    whatsAppAvailable.mockResolvedValue(true);
    create.mockResolvedValue({
      invitation: { id: "inv-2", email: "dono@empresa.com" },
      url: "https://crm/convite/tok",
      whatsAppSent: true,
    });
    openDialog();
    goToDocuments();
    next();
    fireEvent.click(await screen.findByLabelText("Enviar convite pelo WhatsApp da empresa"));
    fireEvent.change(screen.getByLabelText("WhatsApp do convidado"), {
      target: { value: "34999998888" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Enviar convite" }));

    await waitFor(() => expect(create).toHaveBeenCalled());
    expect(create.mock.calls[0][0].whatsappPhone).toBe("34999998888");
  });

  it("não sai da primeira etapa sem e-mail válido", () => {
    openDialog();
    next();

    expect(screen.getByRole("alert").textContent).toBe("Informe um e-mail válido.");
    expect(screen.getByLabelText("E-mail do convidado")).toBeTruthy();
  });

  it("envia o convite e depois anexa os documentos escolhidos", async () => {
    create.mockResolvedValue({
      invitation: { id: "inv-1", email: "dono@empresa.com" },
      link: "https://crm/convite/tok",
      emailSent: true,
    });
    uploadDocument.mockResolvedValue({});
    openDialog();
    goToDocuments();
    const file = new File(["%PDF-1.4"], "contrato.pdf", { type: "application/pdf" });
    fireEvent.change(screen.getByLabelText("Anexar documentos da empresa (opcional)"), {
      target: { files: [file] },
    });
    expect(screen.getByText("contrato.pdf")).toBeTruthy();
    next();
    expect(screen.getByText("dono@empresa.com")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Enviar convite" }));

    await waitFor(() => expect(uploadDocument).toHaveBeenCalledWith("inv-1", file));
    expect(create.mock.calls[0][0].email).toBe("dono@empresa.com");
  });
});
