"use client";

import { useMemo } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { ChevronRight, Home } from "lucide-react";
import { cn } from "@/lib/utils";
import { ROUTES } from "@/lib/constants";
import { useEntityNames } from "./usePageEntityName";

const routeLabels: Record<string, string> = {
  crm: "CRM",
  dashboard: "Dashboard",
  tenants: "Empresas",
  users: "Usuários",
  profile: "Meu Perfil",
  new: "Nova",
  edit: "Editar",
  leads: "Leads",
  contacts: "Contatos",
  pipeline: "Pipeline",
  "central-vendas": "Central de vendas",
  produtos: "Produtos",
  pedidos: "Pedidos",
  chat: "Chat",
  campaigns: "Campanhas",
  estoque: "Estoque",
  reports: "Relatórios",
  settings: "Configurações",
  company: "Minha Empresa",
  roles: "Perfis e Permissões",
  people: "Pessoas",
  customers: "Clientes",
  suppliers: "Fornecedores",
  employees: "Funcionários",
  locations: "Localidades",
  patients: "Pacientes",
  orcamentos: "Orçamentos",
  evolucoes: "Evoluções",
  anotacoes: "Anotações",
  "ficha-clinica": "Procedimentos",
  finance: "Financeiro",
  control: "Controle financeiro",
  "card-fees": "Taxas de cartão",
  "credit-simulator": "Simulador de crédito",
  activities: "Histórico",
  agenda: "Agenda",
  tasks: "Atividades",
  catalog: "Catálogo",
  inbox: "Conversas",
  "team-chat": "Chat interno",
  live: "Painel ao vivo",
  channels: "Canais",
  notifications: "Notificações",
  members: "Equipe",
  invitations: "Convites",
  audit: "Auditoria",
  storage: "Arquivos",
  assistant: "Assistente",
};

/** Caminhos cujo nome no menu difere do nome do segmento. */
const pathLabels: Record<string, string> = {
  [ROUTES.SETTINGS_COMPANY_USERS]: "Equipe",
};

/** Segmentos sem página própria: aparecem como texto, sem link. */
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const pathsWithoutPage = new Set(["/settings"]);

type BreadcrumbProps = {
  className?: string;
};

export function Breadcrumb({ className }: BreadcrumbProps) {
  const pathname = usePathname();
  const entityName = useEntityNames();
  const idPart = pathname.split("/").find((p) => UUID_RE.test(p));
  const idName = idPart ? entityName(idPart) : undefined;

  const segments = useMemo(() => {
    const parts = pathname.split("/").filter(Boolean);
    return parts
      .map((part, index) => {
        const href = "/" + parts.slice(0, index + 1).join("/");
        const isUuid = UUID_RE.test(part);
        if (isUuid) {
          const name = part === idPart ? idName : undefined;
          return name ? { label: name, href, isLast: index === parts.length - 1 } : null;
        }
        const label =
          pathLabels[href] || routeLabels[part] || part.charAt(0).toUpperCase() + part.slice(1);
        return { label, href, isLast: index === parts.length - 1 };
      })
      .filter(Boolean) as { label: string; href: string; isLast: boolean }[];
  }, [pathname, idPart, idName]);

  if (
    segments.length <= 1 &&
    (segments[0]?.label === "Dashboard" || segments[0]?.label === "CRM")
  ) {
    return null;
  }

  return (
    <nav aria-label="Breadcrumb" className={cn("flex items-center text-sm", className)}>
      <ol className="flex items-center gap-1">
        <li>
          <Link
            href={ROUTES.DASHBOARD}
            className="flex items-center gap-1 text-muted-foreground transition-colors hover:text-foreground"
          >
            <Home className="h-3.5 w-3.5" />
          </Link>
        </li>
        {segments.map((segment) => (
          <li key={segment.href} className="flex items-center gap-1">
            <ChevronRight className="h-3.5 w-3.5 text-muted-foreground" />
            {segment.isLast ? (
              <span className="font-medium text-foreground">{segment.label}</span>
            ) : pathsWithoutPage.has(segment.href) ? (
              <span className="text-muted-foreground">{segment.label}</span>
            ) : (
              <Link
                href={segment.href}
                className="text-muted-foreground transition-colors hover:text-foreground"
              >
                {segment.label}
              </Link>
            )}
          </li>
        ))}
      </ol>
    </nav>
  );
}
