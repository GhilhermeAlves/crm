import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { ConcludeDialog } from "@/features/sales/pipeline/components/ConcludeDialog";
import type { ReasonKind } from "@/features/sales/pipeline/types/pipeline.types";

const mutate = vi.fn();
vi.mock("@/features/sales/pipeline/hooks/useOpportunities", () => ({
  useOpportunityReasons: () => ({ data: [{ id: "r1", name: "Preço" }] }),
  useConcludeOpportunity: () => ({ mutate, isPending: false }),
}));

const setup = (kind: ReasonKind) =>
  render(
    <ConcludeDialog
      companyId="c1"
      opportunity={{ id: "o1", title: "Implante" }}
      kind={kind}
      onClose={vi.fn()}
    />,
  );

describe("ConcludeDialog", () => {
  beforeEach(() => mutate.mockReset());

  it("perder exige motivo da lista ou observação", () => {
    setup("LOST");
    const confirm = screen.getByText("Confirmar perda") as HTMLButtonElement;
    expect(confirm.disabled).toBe(true);
    fireEvent.change(screen.getByLabelText("Observação"), { target: { value: "  " } });
    expect(confirm.disabled).toBe(true);
    fireEvent.change(screen.getByLabelText("Motivo"), { target: { value: "r1" } });
    fireEvent.click(confirm);
    expect(mutate.mock.calls[0][0]).toEqual({ kind: "LOST", id: "o1", reasonId: "r1" });
  });

  it("ganhar não exige motivo", () => {
    setup("WON");
    fireEvent.click(screen.getByText("Confirmar ganho"));
    expect(mutate.mock.calls[0][0]).toEqual({ kind: "WON", id: "o1" });
  });
});
