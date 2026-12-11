import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { SlaCard } from "@/features/communication/omnichannel/components/SlaCard";
import type { SlaPolicy } from "@/features/communication/omnichannel/types/omnichannel.types";

const { mutate, data } = vi.hoisted(() => ({
  mutate: vi.fn(),
  data: { policies: [] as unknown[] },
}));

vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useSlaPolicies: () => ({ data: data.policies, isError: false }),
  useQueues: () => ({ data: [{ id: "q-1", name: "Comercial", openConversations: 0 }] }),
  useChangeSlaPolicy: () => ({ mutate, isPending: false }),
}));

const policy = (patch: Partial<SlaPolicy>): SlaPolicy => ({
  queueId: null,
  enabled: true,
  firstAttentionMinutes: 10,
  firstCriticalMinutes: 20,
  resolutionAttentionMinutes: null,
  resolutionCriticalMinutes: null,
  businessHours: true,
  workStart: "08:00",
  workEnd: "18:00",
  workDays: [1, 2, 3, 4, 5],
  countWithAssistant: false,
  ...patch,
});

const critical = () => screen.getByLabelText("Tempo até responder: Crítico (min)");
const chooseSector = () =>
  fireEvent.change(screen.getByLabelText("Setor do prazo"), { target: { value: "q-1" } });

describe("SlaCard", () => {
  beforeEach(() => {
    mutate.mockReset();
    data.policies = [];
  });

  it("começa desligado e liga com os prazos sugeridos", () => {
    render(<SlaCard canEdit />);
    const active = screen.getByLabelText("Usar prazos");
    expect(active.getAttribute("aria-checked")).toBe("false");
    fireEvent.click(active);
    fireEvent.click(screen.getByRole("button", { name: "Sáb" }));
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    expect(mutate.mock.calls[0][0]).toMatchObject({
      type: "save",
      policy: { queueId: null, enabled: true, workDays: [1, 2, 3, 4, 5, 6] },
    });
  });

  it("recusa atenção maior que o crítico", () => {
    render(<SlaCard canEdit />);
    fireEvent.change(critical(), { target: { value: "3" } });
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    expect(screen.getByRole("alert").textContent).toContain("atenção menor que o crítico");
    expect(mutate).not.toHaveBeenCalled();
  });

  it("setor sem prazo próprio parte do padrão", () => {
    data.policies = [policy({})];
    render(<SlaCard canEdit />);
    chooseSector();
    expect(screen.getByText(/usa o prazo padrão/)).toBeTruthy();
    expect((critical() as HTMLInputElement).value).toBe("20");
    expect(screen.queryByRole("button", { name: "Voltar ao padrão" })).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    expect(mutate.mock.calls[0][0].policy.queueId).toBe("q-1");
  });

  it("setor com prazo próprio pode voltar ao padrão", () => {
    data.policies = [policy({}), policy({ queueId: "q-1", firstCriticalMinutes: 45 })];
    render(<SlaCard canEdit />);
    chooseSector();
    expect((critical() as HTMLInputElement).value).toBe("45");
    fireEvent.click(screen.getByRole("button", { name: "Voltar ao padrão" }));
    expect(mutate).toHaveBeenCalledWith({ type: "delete", queueId: "q-1" });
  });

  it("sem permissão, só mostra", () => {
    render(<SlaCard canEdit={false} />);
    expect(screen.queryByRole("button", { name: "Salvar" })).toBeNull();
  });
});
