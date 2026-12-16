import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import PersonPage from "@/app/(dashboard)/people/[id]/page";

const state = vi.hoisted(() => ({ roles: [] as string[], health: true }));
vi.mock("next/navigation", () => ({
  useParams: () => ({ id: "p1" }),
  useRouter: () => ({ push: vi.fn() }),
}));
vi.mock("@/components/navigation/usePageEntityName", () => ({ usePageEntityName: vi.fn() }));
vi.mock("@/features/identity/modules/hooks/useCompanyModules", () => ({
  useActiveCompanyModules: () => ({ isEnabled: () => true }),
}));
vi.mock("@/features/masterdata/people/components/IdentityFields", () => ({
  IdentityFields: () => null,
}));
vi.mock("@/features/masterdata/people/hooks/usePeople", () => ({
  usePerson: () => ({
    data: {
      id: "p1",
      name: "Maria",
      personType: "F",
      roles: state.roles,
      healthSegment: state.health,
      addresses: [],
      contacts: [],
      active: true,
      deleted: false,
      openIssues: 0,
    },
  }),
  usePeoplePermissions: () => ({
    canUpdate: true,
    canDelete: true,
    canSensitive: true,
    canBank: true,
    canSuppliers: true,
    canEmployees: true,
  }),
  usePeopleMutation: () => ({ mutate: vi.fn(), isPending: false }),
  useUpdatePerson: () => ({ mutate: vi.fn(), isPending: false }),
  useRequiredKeys: () => [],
}));

const tabs = () => screen.getAllByRole("tab").map((t) => t.textContent);
const record = () => screen.queryByRole("link", { name: "Abrir ficha clínica" });

describe("PersonPage", () => {
  beforeEach(() => {
    state.health = true;
  });

  it("paciente: sem fornecedor, funcionário e banco, com a ficha clínica no topo", () => {
    state.roles = ["CUSTOMER", "PATIENT"];
    render(<PersonPage />);
    expect(tabs()).toContain("Paciente");
    for (const tab of ["Fornecedor", "Funcionário", "Dados bancários"]) {
      expect(tabs()).not.toContain(tab);
    }
    expect(record()?.getAttribute("href")).toBe("/patients/p1");
    expect(screen.queryByText("Cliente")).toBeNull();
  });

  it("paciente que também é funcionário mantém as abas desse papel", () => {
    state.roles = ["CUSTOMER", "PATIENT", "EMPLOYEE"];
    render(<PersonPage />);
    expect(tabs()).toEqual(expect.arrayContaining(["Funcionário", "Dados bancários"]));
    expect(tabs()).not.toContain("Fornecedor");
  });

  it("fornecedor continua com as abas dele e sem ficha clínica", () => {
    state.roles = ["SUPPLIER"];
    render(<PersonPage />);
    expect(tabs()).toEqual(expect.arrayContaining(["Fornecedor", "Dados bancários"]));
    expect(record()).toBeNull();
  });

  it("fora da saúde a aba continua Cliente", () => {
    state.health = false;
    state.roles = ["CUSTOMER"];
    render(<PersonPage />);
    expect(tabs()).toContain("Cliente");
    expect(record()).toBeNull();
  });
});
