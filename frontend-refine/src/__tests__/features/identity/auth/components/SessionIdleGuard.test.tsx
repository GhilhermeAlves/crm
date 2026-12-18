import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { act, fireEvent, render, screen } from "@testing-library/react";
import * as React from "react";
import { SessionIdleGuard } from "@/features/identity/auth/components/SessionIdleGuard";
import {
  LAST_ACTIVITY_KEY,
  SESSION_IDLE_LIMIT_MS,
  SESSION_IDLE_WARNING_MS,
} from "@/features/identity/auth/lib/session-idle";

const { logoutMock, refreshMock } = vi.hoisted(() => ({
  logoutMock: vi.fn(),
  refreshMock: vi.fn(),
}));

vi.mock("@/lib/gateway-auth", () => ({
  logoutWithGateway: logoutMock,
  refreshGatewaySession: refreshMock,
}));

const UNTIL_WARNING_MS = SESSION_IDLE_LIMIT_MS - SESSION_IDLE_WARNING_MS;

async function advance(ms: number) {
  await act(async () => {
    vi.advanceTimersByTime(ms);
  });
}

describe("SessionIdleGuard", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    window.localStorage.clear();
    logoutMock.mockReset();
    refreshMock.mockReset();
    window.history.replaceState(null, "", "/crm/pacientes?aba=1");
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it("não mostra o aviso enquanto há uso", async () => {
    render(<SessionIdleGuard />);
    await advance(UNTIL_WARNING_MS - 1_000);
    fireEvent.keyDown(window);
    await advance(30 * 60 * 1000);
    expect(screen.queryByText("Você ainda está aí?")).toBeNull();
  });

  it("mostra a contagem regressiva depois de 59 minutos sem uso", async () => {
    render(<SessionIdleGuard />);
    await advance(UNTIL_WARNING_MS + 1_000);
    expect(screen.getByText("Você ainda está aí?")).toBeTruthy();
    expect(screen.getByText(/59 segundos/)).toBeTruthy();
    await advance(10_000);
    expect(screen.getByText(/49 segundos/)).toBeTruthy();
  });

  it("encerra a sessão e volta ao login quando a contagem termina", async () => {
    render(<SessionIdleGuard />);
    await advance(SESSION_IDLE_LIMIT_MS + 1_000);
    expect(logoutMock).toHaveBeenCalledTimes(1);
    expect(logoutMock).toHaveBeenCalledWith("/login?redirect=%2Fcrm%2Fpacientes%3Faba%3D1");
  });

  it("mexer o mouse com o aviso aberto não cancela a contagem", async () => {
    render(<SessionIdleGuard />);
    await advance(UNTIL_WARNING_MS + 1_000);
    fireEvent.mouseMove(window);
    await advance(SESSION_IDLE_WARNING_MS);
    expect(logoutMock).toHaveBeenCalledTimes(1);
  });

  it("continuar conectado renova a sessão e fecha o aviso", async () => {
    refreshMock.mockResolvedValue(true);
    render(<SessionIdleGuard />);
    await advance(UNTIL_WARNING_MS + 1_000);

    await act(async () => {
      fireEvent.click(screen.getByRole("button", { name: /Continuar conectado/ }));
    });

    expect(refreshMock).toHaveBeenCalledTimes(1);
    await advance(2_000);
    expect(screen.queryByText("Você ainda está aí?")).toBeNull();
    await advance(UNTIL_WARNING_MS - 5_000);
    expect(logoutMock).not.toHaveBeenCalled();
  });

  it("volta ao login quando a renovação falha", async () => {
    refreshMock.mockResolvedValue(false);
    render(<SessionIdleGuard />);
    await advance(UNTIL_WARNING_MS + 1_000);

    await act(async () => {
      fireEvent.click(screen.getByRole("button", { name: /Continuar conectado/ }));
    });

    expect(logoutMock).toHaveBeenCalledTimes(1);
  });

  it("uso em outra aba mantém esta conectada", async () => {
    render(<SessionIdleGuard />);
    await advance(UNTIL_WARNING_MS - 1_000);
    window.localStorage.setItem(LAST_ACTIVITY_KEY, String(Date.now()));
    await advance(5_000);
    expect(screen.queryByText("Você ainda está aí?")).toBeNull();
  });
});
