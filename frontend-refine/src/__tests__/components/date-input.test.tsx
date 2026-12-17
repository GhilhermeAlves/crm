import { useState } from "react";
import { fireEvent, render, screen } from "@testing-library/react";
import { useForm } from "react-hook-form";
import { describe, expect, it, vi } from "vitest";
import { DateInput } from "@/components/ui/date-input";

function Controlled({ type }: { type?: "date" | "datetime-local" | "month" }) {
  const [value, setValue] = useState(type === "month" ? "2026-12" : "2026-12-10");
  return (
    <DateInput
      aria-label="Data"
      type={type}
      value={value}
      onChange={(e) => setValue(e.target.value)}
    />
  );
}

const field = () => screen.getByLabelText("Data") as HTMLInputElement;
const open = () => fireEvent.click(screen.getByLabelText("Abrir calendário"));
const day = (n: string) =>
  screen
    .getAllByRole("gridcell")
    .find((c) => c.textContent === n)!
    .querySelector("button")!;

describe("DateInput", () => {
  it("escolhe o dia no calendário", () => {
    render(<Controlled />);
    open();
    fireEvent.click(day("15"));
    expect(field().value).toBe("2026-12-15");
  });

  it("aceita digitação e permite limpar", () => {
    render(<Controlled />);
    fireEvent.change(field(), { target: { value: "2027-01-02" } });
    expect(field().value).toBe("2027-01-02");
    open();
    fireEvent.click(screen.getByText("Limpar"));
    expect(field().value).toBe("");
  });

  it("escolhe o mês", () => {
    render(<Controlled type="month" />);
    open();
    fireEvent.click(screen.getByText("Mar"));
    expect(field().value).toBe("2026-03");
  });

  it("entrega data e hora ao register do formulário", async () => {
    const submit = vi.fn();
    function Form() {
      const { register, handleSubmit } = useForm({ defaultValues: { at: "2026-12-10T09:30" } });
      return (
        <form onSubmit={handleSubmit((v) => submit(v))}>
          <DateInput aria-label="Data" type="datetime-local" {...register("at")} />
          <button>Enviar</button>
        </form>
      );
    }
    render(<Form />);
    open();
    fireEvent.click(day("15"));
    fireEvent.click(screen.getByText("Enviar"));
    await vi.waitFor(() => expect(submit).toHaveBeenCalledWith({ at: "2026-12-15T09:30" }));
  });

  it("bloqueado não abre", () => {
    render(<DateInput aria-label="Data" disabled />);
    open();
    expect(screen.queryByRole("grid")).toBeNull();
  });
});
