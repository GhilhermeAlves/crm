import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { ScheduleDialog } from "@/features/communication/omnichannel/components/thread/ScheduleDialog";

const onSubmit = vi.fn();
const setup = () =>
  render(
    <ScheduleDialog
      initialBody="Oi!"
      hasWindow
      isSubmitting={false}
      onClose={vi.fn()}
      onSubmit={onSubmit}
    />,
  );
const type = (label: string, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
const save = () => fireEvent.click(screen.getByRole("button", { name: "Programar" }));

describe("ScheduleDialog", () => {
  beforeEach(() => onSubmit.mockReset());

  it("recusa horário no passado e mensagem vazia", () => {
    setup();
    type("Quando", "2020-01-01T09:00");
    save();
    expect(screen.getByRole("alert").textContent).toContain("futuro");
    type("Mensagem", " ");
    save();
    expect(screen.getByRole("alert").textContent).toContain("Escreva");
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("programa com repetição e regra de feriado", () => {
    setup();
    expect(screen.getByText(/24 horas anteriores/)).toBeTruthy();
    type("Quando", "2099-01-31T09:00");
    expect(screen.queryByText("Não enviar nesse dia")).toBeNull();
    type("Repetição", "MONTHLY");
    type("Se cair em feriado", "SKIP");
    save();
    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({ body: "Oi!", recurrence: "MONTHLY", holidayRule: "SKIP" }),
    );
  });

  it("uma vez só não aceita a regra de pular o dia", () => {
    setup();
    type("Quando", "2099-01-31T09:00");
    type("Repetição", "DAILY");
    type("Se cair em feriado", "SKIP");
    type("Repetição", "ONCE");
    save();
    expect(onSubmit.mock.calls[0][0].holidayRule).toBe("SEND");
  });
});
