import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { CalendarDays, Settings, Users } from "lucide-react";
import { SidebarGroup, groupHasActive } from "@/components/layout/SidebarGroup";
import type { NavGroup } from "@/components/layout/navigation";
import type { MenuBadges } from "@/components/layout/menuBadges";
import { useSidebarStore } from "@/stores/sidebar.store";

let pathname = "/crm";
vi.mock("next/navigation", () => ({ usePathname: () => pathname }));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ permissions: [], roles: [] }),
}));

const modulesState = vi.hoisted(() => ({ enabled: null as string[] | null }));
vi.mock("@/features/identity/modules/hooks/useCompanyModules", () => ({
  useActiveCompanyModules: () => ({
    enabledModules: modulesState.enabled,
    isEnabled: (m: string) => modulesState.enabled === null || modulesState.enabled.includes(m),
  }),
}));

const group: NavGroup = {
  title: "Configurações",
  icon: Settings,
  items: [
    { label: "Equipe", href: "/settings/company/users", icon: Users },
    {
      label: "Agenda",
      href: "/settings/agenda",
      icon: CalendarDays,
      children: [
        { label: "Ajustes gerais", href: "/settings/agenda" },
        { label: "Cadeiras", href: "/settings/agenda/chairs" },
      ],
    },
  ],
};

beforeEach(() => {
  pathname = "/crm";
  modulesState.enabled = null;
  useSidebarStore.setState({ openGroup: null });
});

describe("SidebarGroup com a barra recolhida", () => {
  it("mostra o ícone do grupo e abre os itens e subitens ao lado", () => {
    render(<SidebarGroup group={group} collapsed />);

    const trigger = screen.getByRole("button", { name: "Menu Configurações" });
    fireEvent.click(trigger);

    expect(screen.getByRole("link", { name: "Equipe" }).getAttribute("href")).toBe(
      "/settings/company/users",
    );
    expect(screen.getByRole("link", { name: "Cadeiras" }).getAttribute("href")).toBe(
      "/settings/agenda/chairs",
    );
  });
});

describe("SidebarGroup recolhido com o mouse", () => {
  it("abre ao passar o mouse, resiste ao clique e fecha ao sair", async () => {
    render(<SidebarGroup group={group} collapsed />);
    const trigger = screen.getByRole("button", { name: "Menu Configurações" });

    fireEvent.pointerEnter(trigger);
    expect(screen.getByRole("link", { name: "Equipe" })).toBeTruthy();
    fireEvent.click(trigger);
    expect(screen.getByRole("link", { name: "Equipe" })).toBeTruthy();

    fireEvent.pointerLeave(trigger);
    await waitFor(() => expect(screen.queryByRole("link", { name: "Equipe" })).toBeNull());
  });

  it("não tira o foco de quem está digitando", () => {
    render(
      <>
        <input aria-label="texto" />
        <SidebarGroup group={group} collapsed />
      </>,
    );
    const input = screen.getByLabelText("texto");
    input.focus();
    fireEvent.pointerEnter(screen.getByRole("button", { name: "Menu Configurações" }));
    expect(screen.getByRole("link", { name: "Equipe" })).toBeTruthy();
    expect(document.activeElement).toBe(input);
  });
});

describe("SidebarGroup com contadores", () => {
  const badges: MenuBadges = {
    "/settings/company/users": { count: 3, tone: "warning", label: "3 na fila" },
    "/settings/agenda": { count: 2, tone: "info", label: "2 hoje" },
  };

  it("recolhido mostra o ponto de atenção no ícone", () => {
    render(<SidebarGroup group={group} collapsed badges={badges} />);
    expect(screen.getByTestId("menu-dot").dataset.tone).toBe("warning");
  });

  it("sem pendência não há ponto", () => {
    render(<SidebarGroup group={group} collapsed />);
    expect(screen.queryByTestId("menu-dot")).toBeNull();
  });

  it("fechado mostra a soma; aberto, o número de cada item", () => {
    render(<SidebarGroup group={group} collapsed={false} badges={badges} />);
    expect(screen.getByText("5")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: /Configurações/ }));
    expect(screen.queryByText("5")).toBeNull();
    expect(screen.getByText("3")).toBeTruthy();
    expect(screen.getByText("2")).toBeTruthy();
  });
});

describe("SidebarGroup com a barra aberta", () => {
  it("abre um grupo por vez", () => {
    const other: NavGroup = {
      title: "Outro",
      items: [{ label: "Pessoas", href: "/people", icon: Users }],
    };
    render(
      <>
        <SidebarGroup group={group} collapsed={false} />
        <SidebarGroup group={other} collapsed={false} />
      </>,
    );
    fireEvent.click(screen.getByRole("button", { name: /Configurações/ }));
    fireEvent.click(screen.getByRole("button", { name: /Outro/ }));
    expect(screen.getByText("Pessoas")).toBeTruthy();
    expect(screen.queryByText("Equipe")).toBeNull();
  });

  it("começa fechado fora da seção e abre ao clicar no título", () => {
    render(<SidebarGroup group={group} collapsed={false} />);
    const title = screen.getByRole("button", { name: /Configurações/ });

    expect(title.getAttribute("aria-expanded")).toBe("false");
    expect(screen.queryByText("Equipe")).toBeNull();
    fireEvent.click(title);
    expect(screen.getByText("Equipe")).toBeTruthy();
  });

  it("ao entrar no portal começa fechado mesmo na página do grupo", () => {
    pathname = "/settings/agenda/chairs";
    render(<SidebarGroup group={group} collapsed={false} />);
    expect(
      screen.getByRole("button", { name: /Configurações/ }).getAttribute("aria-expanded"),
    ).toBe("false");
  });

  it("abre o grupo ao navegar para uma página dele", () => {
    const { rerender } = render(<SidebarGroup group={group} collapsed={false} />);
    pathname = "/settings/agenda/chairs";
    rerender(<SidebarGroup group={group} collapsed={false} />);
    expect(
      screen.getByRole("button", { name: /Configurações/ }).getAttribute("aria-expanded"),
    ).toBe("true");
  });
});

describe("groupHasActive", () => {
  it("considera itens e subitens", () => {
    expect(groupHasActive(group.items, "/settings/agenda/chairs")).toBe(true);
    expect(groupHasActive(group.items, "/settings/company/users/123")).toBe(true);
    expect(groupHasActive(group.items, "/crm")).toBe(false);
  });
});

describe("SidebarGroup e módulos da empresa", () => {
  const clinicGroup: NavGroup = {
    title: "Principal",
    icon: Settings,
    items: [
      { label: "Agenda", href: "/agenda", icon: CalendarDays, module: "AGENDA" },
      { label: "Pacientes", href: "/patients", icon: Users, module: "PATIENTS" },
      { label: "Contatos", href: "/contacts", icon: Users, module: "CRM" },
    ],
  };

  it("esconde itens de módulos desligados", () => {
    modulesState.enabled = ["AGENDA", "PATIENTS"];
    pathname = "/agenda";
    render(<SidebarGroup group={clinicGroup} collapsed={false} />);
    fireEvent.click(screen.getByRole("button", { name: /Principal/ }));

    expect(screen.getByText("Pacientes")).toBeTruthy();
    expect(screen.queryByText("Contatos")).toBeNull();
  });

  it("mostra tudo enquanto os módulos não carregaram", () => {
    modulesState.enabled = null;
    pathname = "/agenda";
    render(<SidebarGroup group={clinicGroup} collapsed={false} />);
    fireEvent.click(screen.getByRole("button", { name: /Principal/ }));

    expect(screen.getByText("Pacientes")).toBeTruthy();
    expect(screen.getByText("Contatos")).toBeTruthy();
  });
});

describe("Submenu de um item", () => {
  const people: NavGroup = {
    items: [
      {
        label: "Pessoas",
        href: "/people",
        icon: Users,
        children: [
          { label: "Todas as pessoas", href: "/people" },
          { label: "Fornecedores", href: "/people/suppliers" },
        ],
      },
      {
        label: "Financeiro",
        href: "/finance",
        icon: CalendarDays,
        children: [{ label: "Controle financeiro", href: "/finance/control" }],
      },
    ],
  };
  const menu = () => <SidebarGroup group={people} collapsed={false} />;

  it("abre ao entrar na seção, fecha no clique e fecha ao sair dela", () => {
    pathname = "/people/suppliers";
    const { rerender } = render(menu());
    expect(screen.getByText("Fornecedores")).toBeTruthy();

    fireEvent.click(screen.getByRole("link", { name: "Pessoas", expanded: true }));
    expect(screen.queryByText("Fornecedores")).toBeNull();
    fireEvent.click(screen.getByRole("link", { name: "Pessoas", expanded: false }));
    expect(screen.getByText("Fornecedores")).toBeTruthy();

    pathname = "/finance/control";
    rerender(menu());
    expect(screen.queryByText("Fornecedores")).toBeNull();
    expect(screen.getByText("Controle financeiro")).toBeTruthy();
  });
});

describe("seta do submenu", () => {
  it("recolhe e abre os subitens sem trocar de página", () => {
    pathname = "/settings/agenda/chairs";
    useSidebarStore.setState({ openGroup: "Configurações" });
    render(<SidebarGroup group={group} collapsed={false} />);

    fireEvent.click(screen.getByRole("button", { name: "Recolher o submenu Agenda" }));
    expect(screen.queryByRole("link", { name: "Cadeiras" })).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "Abrir o submenu Agenda" }));
    expect(screen.getByRole("link", { name: "Cadeiras" })).toBeTruthy();
  });

  it("também aparece no menu da barra recolhida", () => {
    render(<SidebarGroup group={group} collapsed />);
    fireEvent.click(screen.getByRole("button", { name: "Menu Configurações" }));

    fireEvent.click(screen.getByRole("button", { name: "Recolher o submenu Agenda" }));
    expect(screen.queryByRole("link", { name: "Cadeiras" })).toBeNull();
    expect(screen.getByRole("link", { name: "Agenda" })).toBeTruthy();
  });
});
