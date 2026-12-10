import type { ReactNode } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useMoveCard } from "@/features/sales/pipeline/hooks/useBoard";
import { BoardService } from "@/features/sales/pipeline/services/pipeline.service";
import type { Board } from "@/features/sales/pipeline/types/pipeline.types";
import { board, card } from "../fixtures";

vi.mock("sonner", () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

const KEY = ["opportunities", "c1", "p1", "board", { sort: "POSITION" }, 50];

describe("useMoveCard", () => {
  beforeEach(() => vi.restoreAllMocks());

  it("move na hora e devolve o cartão quando o servidor recusa", async () => {
    const client = new QueryClient();
    client.setQueryData(KEY, board([card("a")]));
    const wrapper = ({ children }: { children: ReactNode }) => (
      <QueryClientProvider client={client}>{children}</QueryClientProvider>
    );
    let refuse: (error: Error) => void = () => {};
    const moveTo = vi
      .spyOn(BoardService, "moveTo")
      .mockReturnValue(new Promise((_, reject) => (refuse = reject)));
    const { result } = renderHook(() => useMoveCard("c1", "p1"), { wrapper });
    const stageOf = () =>
      client.getQueryData<Board>(KEY)!.columns.find((c) => c.cards.length > 0)!.key;

    act(() => result.current.mutate({ card: card("a"), stageId: "s2" }));
    await waitFor(() => expect(stageOf()).toBe("s2"));
    await waitFor(() =>
      expect(moveTo).toHaveBeenCalledWith("c1", "a", {
        stageId: "s2",
        fromStageId: "s1",
        afterId: undefined,
      }),
    );

    act(() => refuse(new Error("Outra pessoa já moveu")));
    await waitFor(() => expect(stageOf()).toBe("s1"));
  });
});
