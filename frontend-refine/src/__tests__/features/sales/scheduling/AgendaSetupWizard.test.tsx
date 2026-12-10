import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";

const { save, perms } = vi.hoisted(() => ({ save: vi.fn(), perms: vi.fn() }));

vi.mock("@/features/identity/members/hooks/useMembers", () => ({
  useMembers: () => ({
    data: [
      { userId: "u-1", name: "Ana", email: "ana@x.com", status: "ACTIVE" },
      { userId: "u-2", name: "Bruno", email: "bruno@x.com", status: "INACTIVE" },
    ],
  }),
}));
vi.mock("@/features/sales/scheduling/hooks/useScheduling", () => ({
  useAppointmentTypes: () => ({ data: [] }),
  useAgendaSetup: () => ({ mutate: save, isPending: false }),
}));
vi.mock("@/features/sales/scheduling/schemas/scheduling.schema", () => ({
  useSchedulingPermissions: perms,
}));

import { AgendaNotReady } from "@/features/sales/scheduling/components/AgendaSetupWizard";

const click = (name: string) => fireEvent.click(screen.getByRole("button", { name }));
const type = (label: string, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
const disabled = (name: string) =>
  (screen.getByRole("button", { name }) as HTMLButtonElement).disabled;

describe("AgendaNotReady", () => {
  const onSkip = vi.fn();
  const renderIt = () =>
    render(
      <AgendaNotReady
        companyId="co-1"
        status={{ configured: false, missing: ["PROFESSIONALS", "HOURS"] }}
        onSkip={onSkip}
      />,
    );

  beforeEach(() => {
    vi.clearAllMocks();
    perms.mockReturnValue({ canConfigure: true });
  });

  it("percorre os três passos e grava tudo de uma vez", () => {
    renderIt();
    expect(screen.getByText("Falta definir: Quem atende, Horários.")).toBeTruthy();
    click("Configurar agenda agora");
    expect(screen.queryByLabelText("Bruno")).toBeNull();
    expect(disabled("Continuar")).toBe(true);
    fireEvent.click(screen.getByLabelText("Ana"));
    click("Continuar");

    type("Nome do atendimento", "Consulta");
    type("Duração em minutos", "2");
    expect(disabled("Continuar")).toBe(true);
    type("Duração em minutos", "40");
    click("Continuar");

    click("Sex");
    type("Fim do intervalo", "19:00");
    expect(disabled("Concluir")).toBe(true);
    type("Fim do intervalo", "14:00");
    expect(save).not.toHaveBeenCalled();
    click("Concluir");
    expect(save.mock.calls[0][0]).toEqual({
      hostIds: ["u-1"],
      typeName: "Consulta",
      durationMinutes: 40,
      weekdays: [1, 2, 3, 4],
      periods: [
        { start: "08:00", end: "12:00" },
        { start: "14:00", end: "18:00" },
      ],
    });
  });

  it("quem não pode configurar vê a orientação e ainda abre a agenda", () => {
    perms.mockReturnValue({ canConfigure: false });
    renderIt();
    expect(screen.getByText(/Peça a quem administra a conta/)).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Configurar agenda agora" })).toBeNull();
    click("Ver a agenda mesmo assim");
    expect(onSkip).toHaveBeenCalled();
  });
});
