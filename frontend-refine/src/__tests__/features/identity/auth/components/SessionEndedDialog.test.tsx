import { describe, it, expect, vi, beforeEach } from "vitest";
import { act, fireEvent, render, screen } from "@testing-library/react";
import * as React from "react";
import { SessionEndedDialog } from "@/features/identity/auth/components/SessionEndedDialog";
import { notifySessionEnded, onSessionEnded } from "@/lib/session-events";

const { logoutMock } = vi.hoisted(() => ({ logoutMock: vi.fn() }));

vi.mock("@/lib/gateway-auth", () => ({
  logoutWithGateway: logoutMock,
}));

describe("SessionEndedDialog", () => {
  beforeEach(() => {
    logoutMock.mockReset();
    window.history.replaceState(null, "", "/crm/agenda");
  });

  it("fica fechado enquanto a sessão está válida", () => {
    render(<SessionEndedDialog />);
    expect(screen.queryByText("Sua sessão expirou")).toBeNull();
  });

  it("avisa o novo login quando a sessão acaba e volta para a mesma tela", async () => {
    render(<SessionEndedDialog />);

    let handled = false;
    await act(async () => {
      handled = notifySessionEnded();
    });

    expect(handled).toBe(true);
    expect(screen.getByText("Sua sessão expirou")).toBeTruthy();
    expect(screen.getByText(/no máximo 4 horas/)).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: /Fazer login novamente/ }));
    expect(logoutMock).toHaveBeenCalledWith("/login?redirect=%2Fcrm%2Fagenda");
  });

  it("sem o aviso montado, ninguém trata o fim da sessão", () => {
    const stop = onSessionEnded(() => undefined, { passive: true });
    expect(notifySessionEnded()).toBe(false);
    stop();
  });
});
