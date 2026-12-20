import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import UnsubscribePage from "@/app/(public)/descadastro/page";

const search = new URLSearchParams("t=abc");
vi.mock("next/navigation", () => ({ useSearchParams: () => search }));

beforeEach(() => {
  global.fetch = vi.fn();
});

describe("descadastro", () => {
  it("confirma quando o link é válido", async () => {
    (global.fetch as ReturnType<typeof vi.fn>).mockResolvedValue({ ok: true, status: 204 });
    render(<UnsubscribePage />);
    await waitFor(() => expect(screen.getByText(/não vai mais receber/)).toBeTruthy());
    expect(global.fetch).toHaveBeenCalledWith(
      "/api/v1/public/email/unsubscribe",
      expect.objectContaining({ method: "POST" }),
    );
  });

  it("explica quando o link é inválido", async () => {
    (global.fetch as ReturnType<typeof vi.fn>).mockResolvedValue({ ok: false, status: 400 });
    render(<UnsubscribePage />);
    await waitFor(() => expect(screen.getByText(/link não é válido/)).toBeTruthy());
  });
});
