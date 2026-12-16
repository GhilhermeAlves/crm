import { expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import McpPage from "@/app/(dashboard)/connections/integrations/mcp/page";

const mutate = vi.hoisted(() => vi.fn());
vi.mock("@/features/connections/hooks/usePlatform", () => {
  const data = {
    enabled: true,
    enabledTools: [],
    availableTools: [
      {
        name: "search_contacts",
        title: "Buscar contatos",
        group: "Contatos",
        description: "Encontra pacientes por nome.",
        permission: "contact:read",
      },
    ],
  };
  return {
    useMcpSettings: () => ({ data, isLoading: false }),
    useSaveMcp: () => ({ mutate, isPending: false }),
  };
});

it("mostra o nome amigável e salva o identificador técnico", () => {
  render(<McpPage />);
  expect(screen.getByRole("heading", { name: "Contatos" })).toBeTruthy();
  expect(screen.queryByText(/search_contacts|contact:read/)).toBeNull();
  fireEvent.click(screen.getByRole("checkbox", { name: /Buscar contatos/ }));
  fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
  expect(mutate).toHaveBeenCalledWith({ enabled: true, tools: ["search_contacts"] });
});
