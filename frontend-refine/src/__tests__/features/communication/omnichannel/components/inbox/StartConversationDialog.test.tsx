import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { StartConversationDialog } from "@/features/communication/omnichannel/components/inbox/StartConversationDialog";
import { writeWabaId } from "@/features/communication/omnichannel/utils/templates";
import type { Channel } from "@/features/communication/omnichannel/types/omnichannel.types";

const start = vi.hoisted(() => vi.fn());
vi.mock("@/features/communication/omnichannel/hooks/useTemplates", () => ({
  useStartConversation: () => ({ mutate: start, isPending: false }),
  useApprovedTemplates: () => ({
    data: [
      {
        id: "t1",
        name: "retorno",
        language: "pt_BR",
        category: "UTILITY",
        body: "Oi {{1}}, podemos falar sobre {{2}}?",
        variables: ["1", "2"],
      },
    ],
    isError: false,
  }),
}));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { companyId: "c1" } }),
}));
vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can: () => false }),
}));
vi.mock("@/features/masterdata/contacts/hooks/useContacts", () => ({
  useContacts: () => ({ data: [] }),
}));

const channel = (over: Partial<Channel>): Channel => ({
  id: "ch1",
  companyId: "c1",
  type: "WHATSAPP",
  provider: "EVOLUTION",
  name: "Comercial",
  status: "ACTIVE",
  externalId: null,
  config: null,
  secretsRef: null,
  createdAt: "",
  updatedAt: "",
  ...over,
});
const type = (label: string, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
const submit = () => fireEvent.click(screen.getByRole("button", { name: "Enviar e abrir" }));

describe("Iniciar conversa", () => {
  const onStarted = vi.fn();
  const open = (channels: Channel[]) =>
    render(<StartConversationDialog channels={channels} onClose={vi.fn()} onStarted={onStarted} />);
  beforeEach(() => {
    start.mockReset();
    onStarted.mockReset();
  });

  it("no QR Code envia o texto e abre a conversa", () => {
    open([channel({})]);
    type("Número com DDD", "11988887777");
    submit();
    expect(start).not.toHaveBeenCalled();
    type("Mensagem", " Olá ");
    submit();
    const [request, options] = start.mock.calls[0];
    expect(request).toMatchObject({ channelId: "ch1", phone: "11988887777", body: "Olá" });
    options.onSuccess({ conversationId: "conv-9" });
    expect(onStarted).toHaveBeenCalledWith("conv-9");
  });

  it("no canal oficial exige o modelo com todos os campos", () => {
    open([channel({ provider: "META_CLOUD" })]);
    type("Número com DDD", "11988887777");
    type("Modelo aprovado", "t1");
    type("Campo 1", "Ana");
    submit();
    expect(start).not.toHaveBeenCalled();
    type("Campo 2", "o orçamento");
    expect(screen.getByText("Oi Ana, podemos falar sobre o orçamento?")).toBeTruthy();
    submit();
    expect(start.mock.calls[0][0]).toMatchObject({
      templateId: "t1",
      values: ["Ana", "o orçamento"],
    });
  });

  it("avisa quando não há canal de WhatsApp ativo", () => {
    open([channel({ status: "INACTIVE" }), channel({ id: "ig", type: "INSTAGRAM" })]);
    expect(screen.getByText(/Nenhum canal de WhatsApp ativo/)).toBeTruthy();
  });

  it("guarda o ID da conta sem perder a configuração", () => {
    expect(writeWabaId('{"a":1}', "12345")).toBe('{"a":1,"wabaId":"12345"}');
    expect(writeWabaId("", "")).toBe("");
    expect(writeWabaId("texto", "12345")).toBe("texto");
  });
});
