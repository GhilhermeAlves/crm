import type { ReactNode } from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  REFRESH_INTERVAL_MS,
  useInboxRealtime,
} from "@/features/communication/omnichannel/hooks/useInboxRealtime";
import { useRealtimeStore } from "@/stores/realtime.store";

type Config = {
  beforeConnect: () => Promise<void>;
  onConnect: () => void;
  onWebSocketClose: () => void;
};

const { stomp, ticketMock } = vi.hoisted(() => ({
  stomp: {
    config: null as unknown,
    client: null as unknown as { connectHeaders: unknown },
    subscribe: vi.fn(),
    deactivate: vi.fn(),
  },
  ticketMock: vi.fn(),
}));

vi.mock("@stomp/stompjs", () => ({
  ReconnectionTimeMode: { EXPONENTIAL: 1 },
  Client: class {
    connectHeaders = {};
    subscribe = stomp.subscribe;
    deactivate = stomp.deactivate;
    activate = vi.fn();
    constructor(config: unknown) {
      stomp.config = config;
      stomp.client = this;
    }
  },
}));
vi.mock("@/features/communication/omnichannel/services/omnichannel.service", () => ({
  OmnichannelService: { realtimeTicket: ticketMock },
}));

const config = () => stomp.config as Config;
const receive = (event: object) =>
  stomp.subscribe.mock.lastCall![1]({ body: JSON.stringify(event) });

describe("useInboxRealtime", () => {
  const queryClient = new QueryClient();
  const invalidate = vi.spyOn(queryClient, "invalidateQueries");
  const keys = () => invalidate.mock.calls.map(([f]) => f?.queryKey);
  const start = (companyId: string | null = "c-1") =>
    renderHook(() => useInboxRealtime(companyId), {
      wrapper: ({ children }: { children: ReactNode }) => (
        <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
      ),
    });

  beforeEach(() => {
    vi.useFakeTimers();
    invalidate.mockClear();
    stomp.config = null;
    ticketMock.mockResolvedValue({ ticket: "t-1", inboxTopic: "/topic/companies/c-1/inbox" });
  });
  afterEach(() => vi.useRealTimers());

  it("conecta com bilhete novo a cada tentativa e atualiza o que perdeu", async () => {
    start();
    await config().beforeConnect();
    expect(stomp.client.connectHeaders).toEqual({ ticket: "t-1" });
    config().onConnect();

    expect(stomp.subscribe.mock.lastCall?.[0]).toBe("/topic/companies/c-1/inbox");
    expect(useRealtimeStore.getState().connected).toBe(true);
    expect(keys()).toEqual([
      ["omnichannel", "conversations"],
      ["omnichannel", "conversation"],
    ]);

    config().onWebSocketClose();
    expect(useRealtimeStore.getState().connected).toBe(false);
    ticketMock.mockRejectedValueOnce(new Error("fora do ar"));
    await expect(config().beforeConnect()).resolves.toBeUndefined();
    expect(stomp.client.connectHeaders).toEqual({});
  });

  it("junta os avisos seguidos numa atualização só das conversas citadas", async () => {
    start();
    await config().beforeConnect();
    config().onConnect();
    invalidate.mockClear();

    for (let i = 0; i < 5; i++) receive({ type: "message.new", conversationId: "a" });
    receive({ type: "conversation.updated", conversationId: "b" });
    expect(invalidate).not.toHaveBeenCalled();
    vi.advanceTimersByTime(REFRESH_INTERVAL_MS);
    expect(keys()).toEqual([
      ["omnichannel", "conversations"],
      ["omnichannel", "conversation", "a"],
      ["omnichannel", "conversation", "b"],
    ]);

    invalidate.mockClear();
    vi.advanceTimersByTime(REFRESH_INTERVAL_MS * 3);
    expect(invalidate).not.toHaveBeenCalled();
  });

  it("sem empresa não conecta; ao sair, desconecta", () => {
    start(null);
    expect(stomp.config).toBeNull();
    start().unmount();
    expect(stomp.deactivate).toHaveBeenCalled();
  });
});
