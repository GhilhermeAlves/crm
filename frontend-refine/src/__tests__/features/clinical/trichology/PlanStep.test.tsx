import { expect, it, vi } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { PlanStep } from "@/features/clinical/trichology/components/PlanStep";
import type { AssessmentDetail } from "@/features/clinical/trichology/types/trichology.types";

const service = vi.hoisted(() => ({ planSuggestion: vi.fn(), applyPlan: vi.fn() }));
vi.mock("@/features/clinical/trichology/services/trichology.service", () => ({
  TrichologyService: service,
}));

it("gera o orçamento com o nome dos procedimentos, sem campo de título", async () => {
  service.planSuggestion.mockResolvedValue({
    catalog: [
      { catalogItemId: "a", name: "Microagulhamento", priceCents: 10000 },
      { catalogItemId: "b", name: "Laser", priceCents: 5000 },
    ],
    items: [
      { catalogItemId: "a", sessions: 2, priceCents: 10000, reason: null },
      { catalogItemId: "b", sessions: 1, priceCents: 5000, reason: null },
    ],
    reassessmentMonths: 6,
    notes: null,
  });
  service.applyPlan.mockResolvedValue({ procedures: 3 });
  render(
    <QueryClientProvider client={new QueryClient()}>
      <PlanStep
        companyId="co1"
        contactId="c1"
        assessment={{ id: "x1" } as unknown as AssessmentDetail}
      />
    </QueryClientProvider>,
  );
  fireEvent.click(screen.getByRole("button", { name: "Sugerir plano" }));
  expect(await screen.findByText("Microagulhamento e Laser")).toBeTruthy();
  expect(screen.queryByLabelText("Título do orçamento")).toBeNull();
  fireEvent.click(screen.getByRole("button", { name: "Gerar orçamento" }));
  await waitFor(() => expect(service.applyPlan).toHaveBeenCalled());
  expect(service.applyPlan.mock.calls[0][3].title).toBe("Microagulhamento e Laser");
});
