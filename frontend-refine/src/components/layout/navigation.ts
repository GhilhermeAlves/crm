import type { LucideIcon } from "lucide-react";
import { LionIcon } from "@/components/brand/LionIcon";
import {
  Activity,
  Blocks,
  Smartphone,
  Users,
  GitBranch,
  ShoppingBag,
  BookOpenCheck,
  ReceiptText,
  MessageSquare,
  MessagesSquare,
  Megaphone,
  BarChart3,
  Building2,
  ClipboardList,
  Package,
  Boxes,
  HardDrive,
  Workflow as WorkflowIcon,
  Home,
  Palette,
  Shield,
  UsersRound,
  MailPlus,
  CalendarDays,
  FileText,
  CircleDollarSign,
  LayoutDashboard,
  Briefcase,
  Headphones,
  LineChart,
  Settings,
  ServerCog,
  Cable,
  LayoutGrid,
  Plug,
  Send,
  CreditCard,
} from "lucide-react";
import { ROUTES } from "@/lib/constants";
import {
  segmentHasPatients,
  type CompanyModuleName,
} from "@/features/identity/modules/types/modules.types";

export interface NavItem {
  label: string;
  href: string;
  icon: LucideIcon;
  permission?: string;
  /** Módulo da empresa exigido (V104); some do menu quando desligado. */
  module?: CompanyModuleName;
  /** Segundo módulo exigido: no atalho repetido em outro grupo, o módulo daquele grupo. */
  groupModule?: CompanyModuleName;
  /** Visível só para o dono da plataforma (SUPER_ADMIN), nunca para as empresas clientes. */
  crmAdminOnly?: boolean;
  children?: {
    label: string;
    href: string;
    permission?: string;
    module?: CompanyModuleName;
    crmAdminOnly?: boolean;
    /** Odontologia e Tricologia: o subitem vira Pacientes, com nome e módulo próprios. */
    forPatients?: { label: string; module: CompanyModuleName };
    /** Some na especialidade Genérica: lá o cadastro único é Pessoas (evita dois cadastros iguais). */
    hiddenInGeneric?: boolean;
  }[];
}

export type NavChild = NonNullable<NavItem["children"]>[number];

/** Subitem como a especialidade da empresa o vê. */
export function childForSegment(child: NavChild, segment: string | null | undefined): NavChild {
  return child.forPatients && segmentHasPatients(segment)
    ? { ...child, ...child.forPatients }
    : child;
}

export interface NavGroup {
  title?: string;
  /** Ícone do grupo: aparece no título e, com a barra recolhida, abre o menu do grupo. */
  icon?: LucideIcon;
  /** Fixo no rodapé do menu, fora da rolagem. */
  pinned?: boolean;
  items: NavItem[];
}

export const NAVIGATION: NavGroup[] = [
  {
    title: "Principal",
    icon: LayoutDashboard,
    items: [
      { label: "Início", href: ROUTES.CRM, icon: Home },
      {
        label: "Agenda",
        href: ROUTES.AGENDA,
        icon: CalendarDays,
        permission: "appointment:read",
        module: "AGENDA",
      },
      {
        label: "Pessoas",
        href: ROUTES.PEOPLE,
        icon: UsersRound,
        permission: "person:read",
        // Sem módulo no item: cada cadastro liga e desliga sozinho.
        children: [
          {
            label: "Clientes",
            href: ROUTES.PEOPLE_CUSTOMERS,
            module: "PEOPLE",
            forPatients: { label: "Pacientes", module: "PATIENTS" },
            hiddenInGeneric: true,
          },
          { label: "Pessoas", href: ROUTES.PEOPLE, module: "PEOPLE" },
          { label: "Fornecedores", href: ROUTES.PEOPLE_SUPPLIERS, module: "SUPPLIERS" },
          { label: "Funcionários", href: ROUTES.PEOPLE_EMPLOYEES, module: "EMPLOYEES" },
          { label: "Localidades", href: ROUTES.PEOPLE_LOCATIONS, module: "LOCATIONS" },
        ],
      },
      {
        label: "Atividades",
        href: ROUTES.TASKS,
        icon: ClipboardList,
        permission: "task:page:view",
        module: "TASKS",
      },
    ],
  },
  {
    title: "Comercial",
    icon: Briefcase,
    items: [
      {
        label: "Leads",
        href: ROUTES.LEADS,
        icon: Users,
        permission: "lead:page:view",
        module: "CRM",
      },
      {
        label: "Histórico de interações",
        href: ROUTES.ACTIVITIES,
        icon: MailPlus,
        permission: "activity:page:view",
        module: "CRM",
      },
    ],
  },
  {
    title: "Vendas",
    icon: ShoppingBag,
    items: [
      {
        label: "Pipeline",
        href: ROUTES.PIPELINE,
        icon: GitBranch,
        permission: "pipeline:page:view",
        module: "SALES",
      },
      {
        label: "Central de vendas",
        href: ROUTES.SALES_CENTER,
        icon: BookOpenCheck,
        permission: "pipeline:page:view",
        module: "SALES",
      },
      {
        label: "Pedidos",
        href: ROUTES.ORDERS,
        icon: ReceiptText,
        permission: "opportunity:read",
        module: "SALES",
      },
    ],
  },
  {
    title: "Atendimento",
    icon: Headphones,
    items: [
      {
        label: "Conversas",
        href: ROUTES.INBOX,
        icon: MessageSquare,
        permission: "omnichannel:page:view",
        module: "INBOX",
      },
      {
        label: "Chat interno",
        href: ROUTES.TEAM_CHAT,
        icon: MessagesSquare,
        permission: "team-chat:use",
        module: "INBOX",
      },
      {
        label: "Painel ao vivo",
        href: ROUTES.LIVE,
        icon: Activity,
        permission: "omnichannel:monitor",
        module: "INBOX",
      },
      {
        label: "Léo",
        href: ROUTES.ASSISTANT,
        icon: LionIcon,
        permission: "ai:chat",
        module: "ASSISTANT",
      },
      // Os fluxos de atendimento ficam em Configurações › Atendimento.
    ],
  },
  {
    title: "Campanhas",
    icon: Megaphone,
    items: [
      {
        label: "Follow-ups",
        href: ROUTES.FOLLOW_UP_SEQUENCES,
        icon: ClipboardList,
        permission: "omnichannel:followup:sequence:read",
        module: "FOLLOW_UPS",
      },
      {
        label: "Campanhas",
        href: ROUTES.CAMPAIGNS,
        icon: Megaphone,
        permission: "campaign:page:view",
        module: "CAMPAIGNS",
      },
      {
        label: "Publicações",
        href: ROUTES.PUBLICATIONS,
        icon: MessageSquare,
        permission: "publication:read",
        module: "CAMPAIGNS",
      },
      {
        label: "Automações",
        href: ROUTES.WORKFLOWS,
        icon: WorkflowIcon,
        permission: "workflow:page:view",
        module: "WORKFLOWS",
      },
    ],
  },
  {
    title: "Conexões",
    icon: Cable,
    items: [
      {
        label: "Canais",
        href: ROUTES.CHANNELS,
        icon: Smartphone,
        permission: "omnichannel:page:view",
        module: "CHANNELS",
      },
      // Cada app da Central confere a própria permissão e o próprio módulo.
      { label: "Central de Apps", href: ROUTES.APPS, icon: LayoutGrid },
      {
        label: "Integrações",
        href: ROUTES.CONNECTIONS_INTEGRATIONS,
        icon: Plug,
        children: [
          {
            label: "Receber dados",
            href: ROUTES.INTEGRATIONS_INBOUND,
            permission: "omnichannel:update",
          },
          {
            label: "Conexões HTTP",
            href: ROUTES.INTEGRATIONS_HTTP,
            permission: "omnichannel:update",
          },
          {
            label: "Enviar avisos",
            href: ROUTES.INTEGRATIONS_WEBHOOKS,
            permission: "company:update",
          },
          {
            label: "Chaves de API",
            href: ROUTES.INTEGRATIONS_API_KEYS,
            permission: "company:update",
          },
          {
            label: "Servidor MCP",
            href: ROUTES.INTEGRATIONS_MCP,
            permission: "company:update",
          },
        ],
      },
    ],
  },
  {
    title: "Gestão",
    icon: LineChart,
    items: [
      {
        label: "Financeiro",
        href: ROUTES.FINANCE_CONTROL,
        icon: CircleDollarSign,
        permission: "finance:read",
        module: "FINANCE",
        children: [
          { label: "Controle financeiro", href: ROUTES.FINANCE_CONTROL },
          // Simulador e taxas na mesma tela, em abas: o simulador usa as taxas.
          {
            label: "Simulador e taxas",
            href: ROUTES.FINANCE_CREDIT_SIMULATOR,
            module: "CREDIT_SIMULATOR",
          },
        ],
      },
      // Produtos e serviços são os mesmos itens do catálogo, em abas.
      {
        label: "Catálogo",
        href: ROUTES.CATALOG,
        icon: Package,
        permission: "catalog:read",
        module: "CATALOG",
      },
      {
        label: "Estoque",
        href: ROUTES.INVENTORY,
        icon: Boxes,
        permission: "inventory:read",
        module: "INVENTORY",
      },
      { label: "Arquivos", href: ROUTES.STORAGE, icon: HardDrive, module: "STORAGE" },
      {
        label: "Auditoria",
        href: ROUTES.AUDIT,
        icon: ClipboardList,
        permission: "audit:page:view",
        module: "AUDIT",
      },
      // O painel de relatórios já lista todos os relatórios disponíveis.
      { label: "Relatórios", href: ROUTES.REPORTS, icon: BarChart3, module: "REPORTS" },
    ],
  },
  {
    pinned: true,
    items: [
      // As seções ficam na página de Configurações (SETTINGS_SECTIONS), não no menu.
      { label: "Configurações", href: ROUTES.SETTINGS, icon: Settings },
    ],
  },
  {
    title: "Sistema",
    icon: ServerCog,
    items: [
      { label: "Empresas", href: ROUTES.TENANTS, icon: Building2, crmAdminOnly: true },
      { label: "Módulos", href: ROUTES.COMPANY_MODULES, icon: Blocks, crmAdminOnly: true },
      {
        label: "Perfis e Permissões",
        href: ROUTES.SETTINGS_ROLES,
        icon: Shield,
        permission: "security:page:view",
        module: "ROLES",
      },
      // Ferramenta de desenvolvimento: fora do menu em produção.
      ...(process.env.NODE_ENV === "production"
        ? []
        : [{ label: "Design System", href: ROUTES.DESIGN_SYSTEM, icon: Palette }]),
    ],
  },
];

/**
 * Páginas fora do menu: WhatsApp por QR (aberto pelo modal de Canais) e Telegram do Leo
 * (cartão em Integrações). Ficam aqui para o bloqueio por módulo (acesso direto pela URL)
 * e a busca "Ir para" continuarem valendo.
 */
export const APP_PAGES: NavItem[] = [
  {
    label: "WhatsApp por QR code",
    href: ROUTES.SETTINGS_WHATSAPP,
    icon: Smartphone,
    permission: "omnichannel:update",
    module: "WHATSAPP",
  },
  {
    label: "Telegram (Leo)",
    href: ROUTES.SETTINGS_TELEGRAM,
    icon: Send,
    permission: "company:update",
    module: "TELEGRAM",
  },
];

/** Cores do design system para o cartão (Card accent) e o ícone (gradiente crm). */
export type SettingsTone = {
  accent: "primary" | "purple" | "success" | "warning";
  iconGradient: string;
};

export interface SettingsSection {
  label: string;
  description: string;
  icon: LucideIcon;
  tone: SettingsTone;
  permission?: string;
  module?: CompanyModuleName;
  /** Abas da seção; a seção abre na primeira aba visível. */
  tabs: {
    label: string;
    href: string;
    permission?: string;
    module?: CompanyModuleName;
    crmAdminOnly?: boolean;
  }[];
}

/** Seções da página de Configurações. Cada uma vira um cartão e, dentro dela, abas. */
export const SETTINGS_SECTIONS: SettingsSection[] = [
  {
    label: "Empresa",
    description: "Dados, preferências, cadastro de pessoas e migração",
    icon: Building2,
    tone: { accent: "primary", iconGradient: "bg-crm-gradient-primary" },
    tabs: [
      { label: "Dados da empresa", href: ROUTES.SETTINGS_COMPANY },
      { label: "Preferências", href: `${ROUTES.SETTINGS_COMPANY}/preferences` },
      { label: "Cadastro de pessoas", href: ROUTES.SETTINGS_PERSON_FIELDS, module: "PEOPLE" },
      // Tricologia é a especialidade da empresa, não um módulo: só aparece para quem a tem.
      {
        label: "Especialidade",
        href: ROUTES.SETTINGS_TRICHOLOGY,
        permission: "trichology:settings",
        module: "TRICHOLOGY",
      },
      { label: "Migração de dados", href: ROUTES.SETTINGS_IMPORT, module: "DATA_MIGRATION" },
    ],
  },
  {
    label: "Equipe",
    description: "Usuários e convites da empresa",
    icon: UsersRound,
    tone: { accent: "purple", iconGradient: "bg-crm-gradient-secondary" },
    permission: "user:read",
    tabs: [{ label: "Equipe", href: ROUTES.SETTINGS_COMPANY_USERS }],
  },
  {
    label: "Agenda",
    description: "Horários, cadeiras, feriados e avisos",
    icon: CalendarDays,
    tone: { accent: "success", iconGradient: "bg-crm-gradient-success" },
    permission: "scheduling:configure",
    module: "AGENDA_SETTINGS",
    tabs: [
      { label: "Ajustes gerais", href: ROUTES.SETTINGS_AGENDA },
      { label: "Disponibilidade", href: `${ROUTES.SETTINGS_AGENDA}/availability` },
      { label: "Cadeiras", href: `${ROUTES.SETTINGS_AGENDA}/chairs` },
      { label: "Marcadores", href: `${ROUTES.SETTINGS_AGENDA}/tags` },
      { label: "Feriados", href: `${ROUTES.SETTINGS_AGENDA}/holidays` },
      { label: "Notificações", href: `${ROUTES.SETTINGS_AGENDA}/notifications` },
      { label: "Aniversários", href: `${ROUTES.SETTINGS_AGENDA}/birthday` },
    ],
  },
  {
    label: "Atendimento",
    description: "Filas, modelos, SLA, respostas rápidas, fluxos e motivos",
    icon: Headphones,
    tone: { accent: "warning", iconGradient: "bg-crm-gradient-cyan" },
    permission: "omnichannel:update",
    module: "INBOX",
    tabs: [{ label: "Atendimento", href: ROUTES.SETTINGS_ATTENDANCE }],
  },
  {
    label: "Agente de IA",
    description: "Como o Léo atende e responde",
    icon: LionIcon,
    tone: { accent: "purple", iconGradient: "bg-crm-gradient-info" },
    permission: "ai:agent-config",
    module: "AI_AGENT",
    tabs: [
      { label: "Agentes de IA", href: ROUTES.SETTINGS_AGENTS },
      { label: "Ajustes da empresa", href: ROUTES.SETTINGS_AGENT_CONFIG },
    ],
  },
  {
    label: "Documentos",
    description: "Modelos, anamnese e receituários",
    icon: FileText,
    tone: { accent: "primary", iconGradient: "bg-crm-gradient-primary" },
    module: "DOCUMENTS",
    tabs: [
      { label: "Modelos de documentos", href: ROUTES.SETTINGS_DOCUMENTS },
      { label: "Modelos de anamnese", href: `${ROUTES.SETTINGS_DOCUMENTS}/anamnesis` },
      { label: "Receituários", href: `${ROUTES.SETTINGS_DOCUMENTS}/prescriptions` },
    ],
  },
  {
    label: "Plano e cobrança",
    description: "Assinatura do sistema",
    icon: CreditCard,
    tone: { accent: "warning", iconGradient: "bg-crm-gradient-warning" },
    permission: "company:update",
    tabs: [
      { label: "Plano e cobrança", href: ROUTES.SETTINGS_BILLING },
      { label: "Modelos de taxa", href: ROUTES.CARD_FEE_PRESETS, crmAdminOnly: true },
    ],
  },
];

/**
 * As seções de Configurações no formato de itens de menu, para quem resolve
 * módulo/atalho por rota (ModuleGate, atalhos recentes).
 */
export const SETTINGS_NAV_ITEMS: NavItem[] = SETTINGS_SECTIONS.map((section) => ({
  label: section.label,
  href: section.tabs[0].href,
  icon: section.icon,
  permission: section.permission,
  module: section.module,
  children: section.tabs,
}));
