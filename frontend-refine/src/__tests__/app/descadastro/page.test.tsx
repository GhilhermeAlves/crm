import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import UnsubscribePage from "@/app/(public)/descadastro/page";

let search = new URLSearchParams("t=abc");
vi.mock("next/navigation", () => ({ useSearchParams: () => search }));

beforeEach(() => {
  search = new URLSearchParams("t=abc");
  global.fetch = vi.fn();
});

describe("descadastro", () => {
  it("não chama a API ao abrir: pede confirmação", () => {
    render(<UnsubscribePage />);
    expect(screen.getByText("Não quer mais receber nossos e-mails?")).toBeTruthy();
    expect(screen.getByRole("button", { name: "Confirmar descadastro" })).toBeTruthy();
    expect(global.fetch).not.toHaveBeenCalled();
  });

  it("confirma no clique quando o link é válido", async () => {
    (global.fetch as ReturnType<typeof vi.fn>).mockResolvedValue({ ok: true, status: 204 });
    render(<UnsubscribePage />);
    fireEvent.click(screen.getByRole("button", { name: "Confirmar descadastro" }));
    await waitFor(() => expect(screen.getByText(/não vai mais receber/)).toBeTruthy());
    expect(global.fetch).toHaveBeenCalledWith(
      "/api/v1/public/email/unsubscribe",
      expect.objectContaining({ method: "POST", body: JSON.stringify({ token: "abc" }) }),
    );
  });

  it("explica no clique quando o link é inválido", async () => {
    (global.fetch as ReturnType<typeof vi.fn>).mockResolvedValue({ ok: false, status: 400 });
    render(<UnsubscribePage />);
    fireEvent.click(screen.getByRole("button", { name: "Confirmar descadastro" }));
    await waitFor(() => expect(screen.getByText(/link não é válido/)).toBeTruthy());
  });

  it("sem token mostra inválido na hora, sem botão nem chamada", () => {
    search = new URLSearchParams("");
    render(<UnsubscribePage />);
    expect(screen.getByText(/link não é válido/)).toBeTruthy();
    expect(screen.queryByRole("button")).toBeNull();
    expect(global.fetch).not.toHaveBeenCalled();
  });
});
