import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { GoToDialog } from "@/components/layout/GoToDialog";

const state = vi.hoisted(() => ({ push: vi.fn(), permissions: [] as string[] }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: state.push }) }));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ permissions: state.permissions, roles: [] }),
}));
vi.mock("@/features/identity/modules/hooks/useCompanyModules", () => ({
  useActiveCompanyModules: () => ({ isEnabled: () => true }),
}));

describe("Ir para", () => {
  beforeEach(() => {
    state.push.mockClear();
    state.permissions = ["activity:page:view", "appointment:read"];
  });

  it("acha a página sem acento e abre ao escolher", () => {
    const onOpenChange = vi.fn();
    render(<GoToDialog open onOpenChange={onOpenChange} />);
    fireEvent.change(screen.getByRole("combobox"), { target: { value: "historico" } });
    fireEvent.click(screen.getByRole("option", { name: /Histórico/ }));
    expect(state.push).toHaveBeenCalledWith("/activities");
    expect(onOpenChange).toHaveBeenCalledWith(false);
  });

  it("não lista o que a pessoa não pode abrir nem repete páginas", () => {
    render(<GoToDialog open onOpenChange={vi.fn()} />);
    expect(screen.queryByRole("option", { name: /Pipeline/ })).toBeNull();
    expect(
      screen.getAllByRole("option", { name: /^Agenda\s*(Principal|Atendimento)/ }),
    ).toHaveLength(1);
  });
});
