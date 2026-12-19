import { ROUTES } from "@/lib/constants";
import type { CompanyModuleName } from "@/features/identity/modules/types/modules.types";

/** Catálogo da Central de Apps. `dependency` liga o app às IAs prontas que dependem dele. */
export type AppItem = {
  code: string;
  name: string;
  group: string;
  description: string;
  status: "DISPONIVEL" | "EM_BREVE";
  href: string;
  dependency?: string;
  /** Quem pode abrir o app; sem permissão o cartão some. */
  permission?: string;
  /** Módulo da empresa exigido; desligado, o cartão some. */
  module?: CompanyModuleName;
};

export const APP_GROUPS = [
  "Inteligência artificial",
  "ERP e gestão",
  "CRM",
  "Pagamentos e vendas",
  "Marketing",
  "Telefonia",
  "Agenda",
  "Saúde e beleza",
  "Imóveis",
  "Provedores",
  "Produtividade",
  "Turismo",
  "Desenvolvedores",
] as const;

const soon = (code: string, name: string, group: string, description: string): AppItem => ({
  code,
  name,
  group,
  description,
  status: "EM_BREVE",
  href: "",
});

export const APP_CATALOG: AppItem[] = [
  {
    code: "claude",
    name: "Claude (MCP)",
    group: "Inteligência artificial",
    description: "Ligue o servidor MCP e use o CRM dentro do Claude.",
    status: "DISPONIVEL",
    href: ROUTES.INTEGRATIONS_MCP,
    permission: "company:update",
  },
  {
    code: "chatgpt",
    name: "ChatGPT (MCP)",
    group: "Inteligência artificial",
    description: "Conecte o CRM ao ChatGPT como conector MCP.",
    status: "DISPONIVEL",
    href: ROUTES.INTEGRATIONS_MCP,
    permission: "company:update",
  },
  {
    code: "gemini",
    name: "Gemini (MCP)",
    group: "Inteligência artificial",
    description: "Use o CRM no Gemini por meio de um servidor MCP.",
    status: "DISPONIVEL",
    href: ROUTES.INTEGRATIONS_MCP,
    permission: "company:update",
  },
  {
    code: "conexa",
    name: "Conexa",
    group: "ERP e gestão",
    description: "Gestão de coworking e escritórios virtuais.",
    status: "EM_BREVE",
    href: "",
    dependency: "CONEXA",
  },
  soon("bling", "Bling", "ERP e gestão", "Pedidos, estoque e notas fiscais."),
  {
    code: "pipeline",
    name: "Funil de vendas",
    group: "CRM",
    description: "Funil nativo do CRM usado pelos agentes de vendas.",
    status: "DISPONIVEL",
    href: ROUTES.PIPELINE,
    dependency: "PIPELINE",
    permission: "pipeline:page:view",
    module: "SALES",
  },
  soon("rdstation", "RD Station CRM", "CRM", "Sincronize negócios e contatos."),
  {
    code: "asaas",
    name: "Asaas",
    group: "Pagamentos e vendas",
    description: "Boletos, Pix e cobrança recorrente.",
    status: "DISPONIVEL",
    href: ROUTES.SETTINGS_BILLING,
    dependency: "ASAAS",
    permission: "company:update",
  },
  {
    code: "catalog",
    name: "Catálogo de produtos",
    group: "Pagamentos e vendas",
    description: "Produtos e preços que a IA pode consultar.",
    status: "DISPONIVEL",
    href: `${ROUTES.CATALOG}?tab=produtos`,
    dependency: "CATALOG",
    permission: "catalog:read",
    module: "CATALOG",
  },
  {
    code: "shopify",
    name: "Shopify",
    group: "Pagamentos e vendas",
    description: "Pedidos e status de entrega da loja.",
    status: "EM_BREVE",
    href: "",
    dependency: "SHOPIFY",
  },
  {
    code: "google-review",
    name: "Avaliações do Google",
    group: "Marketing",
    description: "Peça avaliação no Google após o atendimento.",
    status: "EM_BREVE",
    href: "",
    dependency: "GOOGLE_REVIEW",
  },
  soon("meta-ads", "Meta Ads", "Marketing", "Leads de anúncios direto no funil."),
  {
    code: "whatsapp",
    name: "WhatsApp",
    group: "Telefonia",
    description: "Números conectados que os agentes atendem.",
    status: "DISPONIVEL",
    href: ROUTES.CHANNELS,
    dependency: "WHATSAPP",
    permission: "omnichannel:page:view",
    module: "CHANNELS",
  },
  soon("voip", "Telefonia VoIP", "Telefonia", "Ligações atendidas pelo agente de IA."),
  {
    code: "agenda",
    name: "Agenda",
    group: "Agenda",
    description: "Horários livres e tipos de atendimento.",
    status: "DISPONIVEL",
    href: ROUTES.SETTINGS_AGENDA,
    dependency: "AGENDA",
    permission: "scheduling:configure",
    module: "AGENDA_SETTINGS",
  },
  soon("google-calendar", "Google Agenda", "Agenda", "Sincronize compromissos com o Google."),
  soon("memed", "Memed", "Saúde e beleza", "Prescrição digital."),
  soon("zap-imoveis", "ZAP Imóveis", "Imóveis", "Leads de portais imobiliários."),
  {
    code: "isp-erp",
    name: "SGP, IXC ou Hubsoft",
    group: "Provedores",
    description: "Segunda via, desbloqueio e status de conexão.",
    status: "EM_BREVE",
    href: "",
    dependency: "ISP_ERP",
  },
  soon("google-sheets", "Google Planilhas", "Produtividade", "Exporte e importe dados."),
  soon("omnibees", "Omnibees", "Turismo", "Reservas e disponibilidade de hotéis."),
  {
    code: "webhooks",
    name: "Webhooks e API",
    group: "Desenvolvedores",
    description: "Avisos assinados para o seu sistema e chaves de API dx_live_.",
    status: "DISPONIVEL",
    href: ROUTES.INTEGRATIONS_WEBHOOKS,
    permission: "company:update",
  },
];

export const SYSTEM_MODULES = [
  { name: "Atendimento", description: "Caixa de entrada omnichannel.", href: ROUTES.INBOX },
  { name: "Vendas", description: "Funil, pedidos e central de vendas.", href: ROUTES.PIPELINE },
  { name: "Agenda", description: "Compromissos e tipos de atendimento.", href: ROUTES.AGENDA },
  { name: "Relatórios", description: "Indicadores do negócio.", href: ROUTES.REPORTS },
  {
    name: "Agentes de IA",
    description: "Agentes que atendem por você.",
    href: ROUTES.SETTINGS_AGENTS,
  },
  { name: "Automações", description: "Fluxos e gatilhos.", href: ROUTES.WORKFLOWS },
];
