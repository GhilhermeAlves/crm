import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { RelationshipCard } from "@/features/masterdata/contacts/components/RelationshipCard";

const { can, saveProfile, saveTags, profile } = vi.hoisted(() => ({
  can: vi.fn(),
  saveProfile: vi.fn(),
  saveTags: vi.fn(),
  profile: {
    consent: "UNKNOWN",
    defaultQueueId: null,
    defaultQueueName: null,
    defaultAssigneeId: "u-old",
    defaultAssigneeName: "Carlos (saiu)",
    preferredPhone: null,
    companyName: "Padaria Central",
    jobTitle: null,
    phones: ["11999998888"],
    tags: [{ id: "t-1", name: "VIP", color: "#000" }],
    consentHistory: [{ consent: "GRANTED", actorName: "Ana", createdAt: "2026-12-01T10:00:00" }],
    conversationId: null,
    tickets: 0,
    closedTickets: 0,
    wonValue: 0,
  },
}));

vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can }),
}));
vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useInboxAgents: () => ({ data: [{ id: "u-1", name: "Ana" }] }),
  useQueues: () => ({ data: [{ id: "q-1", name: "Comercial", openConversations: 0 }] }),
  useOmnichannelPermissions: () => ({ canTakeover: true, canUpdate: true }),
}));
vi.mock("@/features/masterdata/contacts/hooks/useContacts", () => ({
  useContactProfile: () => ({ data: profile, isError: false }),
  useContactTags: () => ({ data: [] }),
  useUpdateContactProfile: () => ({ mutate: saveProfile, isPending: false }),
  useSetContactTags: () => ({ mutate: saveTags, isPending: false }),
}));

const choose = (label: string, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });

describe("RelationshipCard", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    can.mockReturnValue(true);
  });

  it("salva autorização, carteira e número de uma vez", () => {
    render(<RelationshipCard companyId="co-1" contactId="ct-1" />);
    expect(screen.getByText(/Autorizou · Ana · 01\/12\/2026/)).toBeTruthy();
    // Responsável que saiu da equipe continua visível até alguém trocar.
    expect(screen.getByRole("option", { name: "Carlos (saiu)" })).toBeTruthy();
    choose("Autorização de mensagens", "DENIED");
    choose("Setor", "q-1");
    choose("Responsável fixo", "u-1");
    choose("Número preferido", "11999998888");
    choose("Cargo", "Gerente");
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    expect(saveProfile).toHaveBeenCalledWith({
      consent: "DENIED",
      defaultQueueId: "q-1",
      defaultAssigneeId: "u-1",
      preferredPhone: "11999998888",
      // Empresa e cargo vão juntos: a ficha é gravada inteira.
      companyName: "Padaria Central",
      jobTitle: "Gerente",
    });
  });

  it("inclui e remove etiquetas, sem repetir", () => {
    render(<RelationshipCard companyId="co-1" contactId="ct-1" />);
    const add = () => fireEvent.click(screen.getByRole("button", { name: "Adicionar etiqueta" }));
    choose("Nova etiqueta", "vip");
    add();
    expect(saveTags).not.toHaveBeenCalled();
    choose("Nova etiqueta", " Retorno ");
    add();
    expect(saveTags.mock.calls[0][0]).toEqual(["VIP", "Retorno"]);
    fireEvent.click(screen.getByRole("button", { name: "Remover etiqueta VIP" }));
    expect(saveTags.mock.calls[1][0]).toEqual([]);
  });

  it("sem permissão de editar, só mostra", () => {
    can.mockReturnValue(false);
    render(<RelationshipCard companyId="co-1" contactId="ct-1" />);
    expect(screen.queryByRole("button")).toBeNull();
    expect(screen.getByLabelText("Responsável fixo")).toHaveProperty("disabled", true);
  });
});
