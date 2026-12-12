import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import { SidebarBrand } from "@/components/layout/SidebarBrand";

const state = vi.hoisted(() => ({
  companies: [] as { companyId: string; name: string }[],
}));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { companyId: "c1", name: "maria Souza" } }),
}));
vi.mock("@/features/identity/auth/hooks/useAuthMutations", () => ({
  useMyCompanies: () => ({ data: state.companies }),
}));

describe("Topo do menu", () => {
  beforeEach(() => {
    state.companies = [
      { companyId: "c2", name: "Outra" },
      { companyId: "c1", name: "PG Automação" },
    ];
  });

  it("aberto mostra o nome da empresa ativa", () => {
    render(<SidebarBrand collapsed={false} />);
    expect(screen.getByText("PG Automação")).toBeTruthy();
  });

  it("recolhido mostra a primeira letra", () => {
    render(<SidebarBrand collapsed />);
    expect(screen.getByRole("link", { name: "PG Automação" }).textContent).toBe("P");
  });

  it("sem empresa usa o nome da pessoa", () => {
    state.companies = [];
    render(<SidebarBrand collapsed />);
    expect(screen.getByRole("link", { name: "maria Souza" }).textContent).toBe("M");
  });
});
