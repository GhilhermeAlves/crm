import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { NAVIGATION } from "@/components/layout/navigation";
import { navItemForPath } from "@/components/layout/recentShortcuts";
import { SidebarGroup } from "@/components/layout/SidebarGroup";
import { useSidebarStore } from "@/stores/sidebar.store";

const nav = vi.hoisted(() => ({ pathname: "/crm" }));
vi.mock("next/navigation", () => ({ usePathname: () => nav.pathname }));
const state = vi.hoisted(() => ({
  permissions: [] as string[],
  off: [] as string[],
  segment: null as string | null,
}));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ permissions: state.permissions, roles: [] }),
}));
vi.mock("@/features/identity/modules/hooks/useCompanyModules", () => ({
  useActiveCompanyModules: () => ({
    isEnabled: (m: string) => !state.off.includes(m),
    segment: state.segment,
  }),
}));

const AGENT = [
  "omnichannel:page:view",
  "team-chat:use",
  "contact:page:view",
  "task:page:view",
  "appointment:read",
];

function links(title: string) {
  const group = NAVIGATION.find((g) => g.title === title)!;
  const { container } = render(<SidebarGroup group={group} collapsed={false} />);
  const button = screen.queryByRole("button", { name: title });
  if (button) fireEvent.click(button);
  return Array.from(container.querySelectorAll("a")).map(
    (a) => `${a.textContent} ${a.getAttribute("href")}`,
  );
}

describe("Menu Atendimento", () => {
  beforeEach(() => {
    state.permissions = AGENT;
    state.off = [];
    nav.pathname = "/crm";
    useSidebarStore.setState({ openGroup: null });
  });

  const everyone = ["Conversas /inbox", "Chat interno /team-chat"];

  it("gestor vê as três páginas, na ordem combinada", () => {
    state.permissions = [...AGENT, "omnichannel:monitor"];
    expect(links("Atendimento")).toEqual([...everyone, "Painel ao vivo /live"]);
  });

  it("atendente não vê o painel ao vivo", () => {
    expect(links("Atendimento")).toEqual(everyone);
  });

  it("a agenda fica só em Principal", () => {
    expect(links("Principal")).toContain("Agenda /agenda");
    expect(links("Atendimento")).not.toContain("Agenda /agenda");
  });

  it("cada item respeita a própria permissão", () => {
    state.permissions = ["omnichannel:page:view"];
    expect(links("Atendimento")).toEqual(["Conversas /inbox"]);
  });

  it("empresa sem atendimento não vê o grupo, mas continua com a agenda em Principal", () => {
    state.off = ["INBOX"];
    expect(links("Atendimento")).toEqual([]);
    expect(links("Principal")).toContain("Agenda /agenda");
  });

  it("as páginas que saíram do grupo continuam no menu", () => {
    expect(links("Conexões")).toEqual([
      "Canais /connections/channels",
      "Central de Apps /connections/apps",
    ]);
    // Contatos saiu do menu (a lista é Pessoas); Atividades fica só em Principal.
    expect(NAVIGATION.flatMap((g) => g.items.map((i) => i.href))).not.toContain("/contacts");
    expect(links("Principal")).toContain("Atividades /tasks");
    for (const path of ["/follow-up-sequences", "/campaigns", "/workflows"]) {
      expect(navItemForPath(path)?.href).toBe(path);
    }
  });

  it("só Configurações fica fixo no rodapé; Relatórios vai para Gestão", () => {
    const pinned = NAVIGATION.filter((g) => g.pinned).flatMap((g) => g.items.map((i) => i.href));
    expect(pinned).toEqual(["/settings"]);
    const gestao = NAVIGATION.find((g) => g.title === "Gestão")!.items.map((i) => i.href);
    expect(gestao).toContain("/reports");
  });

  it("Léo fica em Atendimento e Canais tem módulo próprio", () => {
    const atendimento = NAVIGATION.find((g) => g.title === "Atendimento")!.items;
    expect(atendimento.find((i) => i.label === "Léo")?.module).toBe("ASSISTANT");
    const conexoes = NAVIGATION.find((g) => g.title === "Conexões")!.items;
    expect(conexoes.find((i) => i.label === "Canais")?.module).toBe("CHANNELS");
  });

  it("abrir uma página de outro grupo abre o grupo dela", () => {
    const groups = NAVIGATION.filter((g) => g.title);
    const menu = () =>
      groups.map((g) => <SidebarGroup key={g.title} group={g} collapsed={false} />);
    const { rerender } = render(<>{menu()}</>);
    fireEvent.click(screen.getByRole("button", { name: "Atendimento" }));
    nav.pathname = "/tasks";
    rerender(<>{menu()}</>);
    expect(useSidebarStore.getState().openGroup).toBe("Principal");
  });
});

describe("Menu Conexões", () => {
  beforeEach(() => {
    state.off = [];
    nav.pathname = "/crm";
  });

  it("mostra Canais, Central de Apps e Integrações para quem administra", () => {
    state.permissions = [
      "omnichannel:page:view",
      "omnichannel:update",
      "company:update",
      "ai:agent-config",
    ];
    const hrefs = links("Conexões");
    expect(hrefs).toContain("Canais /connections/channels");
    expect(hrefs).toContain("Central de Apps /connections/apps");
    expect(hrefs.some((h) => h.startsWith("Integrações"))).toBe(true);
  });

  it("Integrações some quando nenhuma integração é permitida", () => {
    state.permissions = ["omnichannel:page:view"];
    expect(links("Conexões").some((h) => h.startsWith("Integrações"))).toBe(false);
  });

  it("as rotas antigas apontam para Conexões", () => {
    expect(navItemForPath("/connections/channels")?.href).toBe("/connections/channels");
    expect(navItemForPath("/connections/integrations/email")?.label).toBe("Integrações");
  });
});

describe("Menu Pessoas", () => {
  const people = () =>
    render(
      <SidebarGroup group={NAVIGATION.find((g) => g.title === "Principal")!} collapsed={false} />,
    );
  beforeEach(() => {
    state.off = [];
    state.permissions = [];
    nav.pathname = "/people/customers";
    useSidebarStore.setState({ openGroup: "Principal" });
  });
  const hrefs = () => screen.getAllByRole("link").map((a) => a.textContent);

  const children = () => hrefs().slice(hrefs().indexOf("Pessoas") + 1);

  it.each(["DENTAL", "TRICHOLOGY"])("%s tem Pacientes separado de Pessoas", (s) => {
    state.segment = s;
    people();
    expect(children()).toEqual(
      expect.arrayContaining(["Pacientes", "Pessoas", "Fornecedores", "Funcionários"]),
    );
    expect(hrefs()).not.toContain("Clientes");
  });

  it("desligar Pessoas não tira Pacientes nem os outros cadastros", () => {
    state.segment = "DENTAL";
    state.off = ["PEOPLE"];
    people();
    expect(children()).toEqual(expect.arrayContaining(["Pacientes", "Fornecedores"]));
    expect(children()).not.toContain("Pessoas");
  });

  it("desligar Pacientes não tira Pessoas", () => {
    state.segment = "DENTAL";
    state.off = ["PATIENTS"];
    people();
    expect(children()).toContain("Pessoas");
    expect(children()).not.toContain("Pacientes");
  });

  it("na Genérica o cadastro único é Pessoas (sem Clientes)", () => {
    state.segment = "GENERIC";
    people();
    expect(children()).toContain("Pessoas");
    expect(children()).not.toContain("Clientes");
    expect(children()).not.toContain("Pacientes");
  });

  it("em outra especialidade sem pacientes continua Clientes", () => {
    state.segment = "OCCUPATIONAL_SAFETY";
    people();
    expect(children()).toEqual(expect.arrayContaining(["Clientes", "Pessoas"]));
  });
});
