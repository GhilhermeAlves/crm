"use client";

import Link from "next/link";
import {
  Bot,
  KeyRound,
  Webhook,
  ChevronRight,
  Download,
  Globe,
  Link2,
  Mail,
  Send,
  Smartphone,
  type LucideIcon,
} from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent } from "@/components/ui/card";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { PageTitle } from "@/components/common/PageTitle";
import { ROUTES } from "@/lib/constants";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import type { CompanyModuleName } from "@/features/identity/modules/types/modules.types";
import { ExecutionLogTable } from "@/features/connections/components/integrations/ExecutionLogTable";
import { useConnections, useInboundWebhooks } from "@/features/connections/hooks/useIntegrations";

type Integration = {
  title: string;
  description: string;
  href: string;
  icon: LucideIcon;
  permission: string;
  module?: CompanyModuleName;
};

const INTEGRATIONS: Integration[] = [
  {
    title: "Receber dados",
    description: "Link para outro sistema enviar dados e disparar um fluxo na conversa.",
    href: ROUTES.INTEGRATIONS_INBOUND,
    icon: Download,
    permission: "omnichannel:update",
  },
  {
    title: "Consultar sistema",
    description: "Conexões HTTP usadas nos fluxos e no botão da conversa.",
    href: ROUTES.INTEGRATIONS_HTTP,
    icon: Globe,
    permission: "omnichannel:update",
  },
  {
    title: "Endereços",
    description: "Os links públicos de receber dados e como gerar um novo.",
    href: ROUTES.INTEGRATIONS_ADDRESSES,
    icon: Link2,
    permission: "omnichannel:update",
  },
  {
    title: "Enviar avisos (API e Webhook)",
    description: "O CRM chama o seu sistema quando algo acontece, com assinatura HMAC.",
    href: ROUTES.INTEGRATIONS_WEBHOOKS,
    icon: Webhook,
    permission: "company:update",
  },
  {
    title: "Chaves de API",
    description: "Chaves dx_live_ para outros sistemas usarem a API do CRM.",
    href: ROUTES.INTEGRATIONS_API_KEYS,
    icon: KeyRound,
    permission: "company:update",
  },
  {
    title: "Servidor MCP",
    description: "Use os dados do CRM no Claude, ChatGPT ou Gemini.",
    href: ROUTES.INTEGRATIONS_MCP,
    icon: Bot,
    permission: "company:update",
  },
  {
    title: "WhatsApp por QR code",
    description: "Conecte o número da empresa lendo o QR code com o celular.",
    href: ROUTES.SETTINGS_WHATSAPP,
    icon: Smartphone,
    permission: "omnichannel:update",
    module: "WHATSAPP",
  },
  {
    title: "E-mail da empresa",
    description: "Conta que envia convites e avisos, e o modelo do convite.",
    href: ROUTES.SETTINGS_EMAIL,
    icon: Mail,
    permission: "company:update",
    module: "EMAIL_SETTINGS",
  },
  {
    title: "Telegram (Leo)",
    description: "Converse com o Leo pelo Telegram, por texto ou áudio.",
    href: ROUTES.SETTINGS_TELEGRAM,
    icon: Send,
    permission: "company:update",
    module: "TELEGRAM",
  },
];

function IntegrationCard({ item }: { item: Integration }) {
  return (
    <Link href={item.href} className="group">
      <Card className="h-full transition group-hover:border-primary">
        <CardContent className="flex items-start gap-3 p-4">
          <item.icon className="mt-0.5 h-5 w-5 text-primary" />
          <div className="flex-1">
            <p className="font-medium">{item.title}</p>
            <p className="text-sm text-muted-foreground">{item.description}</p>
          </div>
          <ChevronRight className="h-4 w-4 text-muted-foreground" />
        </CardContent>
      </Card>
    </Link>
  );
}

/** Conexões › Integrações: abas Adicionar, Minhas integrações e Histórico. */
export default function ConnectionsIntegrationsPage() {
  const { can } = useAuthorization();
  const { isEnabled } = useActiveCompanyModules();
  const canManage = can("omnichannel:update");
  const visible = INTEGRATIONS.filter(
    (item) => can(item.permission) && (!item.module || isEnabled(item.module)),
  );
  const { data: inbound = [] } = useInboundWebhooks(canManage);
  const { data: connections = [] } = useConnections(canManage);

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="space-y-1">
        <PageTitle>Integrações</PageTitle>
        <p className="text-sm text-muted-foreground">
          Receba dados de outros sistemas, consulte sistemas durante o atendimento e acompanhe o
          histórico.
        </p>
      </div>
      <Tabs defaultValue="add">
        <TabsList>
          <TabsTrigger value="add">Adicionar</TabsTrigger>
          {canManage && <TabsTrigger value="mine">Minhas integrações</TabsTrigger>}
          {canManage && <TabsTrigger value="history">Histórico</TabsTrigger>}
        </TabsList>
        <TabsContent value="add" className="pt-4">
          {visible.length === 0 ? (
            <p className="text-sm text-muted-foreground">
              Nenhuma integração disponível para o seu perfil.
            </p>
          ) : (
            <div className="grid gap-4 md:grid-cols-2">
              {visible.map((item) => (
                <IntegrationCard key={item.href} item={item} />
              ))}
            </div>
          )}
        </TabsContent>
        {canManage && (
          <TabsContent value="mine" className="space-y-3 pt-4">
            {inbound.length === 0 && connections.length === 0 ? (
              <p className="text-sm text-muted-foreground">
                Nenhuma integração criada. Comece pela aba Adicionar.
              </p>
            ) : (
              <div className="divide-y rounded-md border">
                {inbound.map((w) => (
                  <Link
                    key={w.id}
                    href={`${ROUTES.INTEGRATIONS_INBOUND}/${w.id}`}
                    className="flex items-center gap-3 p-3 hover:bg-muted/40"
                  >
                    <Download className="h-4 w-4 text-primary" />
                    <span className="flex-1 font-medium">{w.name}</span>
                    <Badge variant="secondary">Receber dados</Badge>
                    <Badge variant={w.status === "ACTIVE" ? "secondary" : "outline"}>
                      {w.status === "ACTIVE" ? "Ativo" : "Pausado"}
                    </Badge>
                  </Link>
                ))}
                {connections.map((c) => (
                  <Link
                    key={c.id}
                    href={ROUTES.INTEGRATIONS_HTTP}
                    className="flex items-center gap-3 p-3 hover:bg-muted/40"
                  >
                    <Globe className="h-4 w-4 text-primary" />
                    <span className="flex-1 font-medium">{c.name}</span>
                    <Badge variant="secondary">Consultar sistema</Badge>
                    {c.showInConversation && <Badge variant="outline">Na conversa</Badge>}
                  </Link>
                ))}
              </div>
            )}
          </TabsContent>
        )}
        {canManage && (
          <TabsContent value="history" className="pt-4">
            <ExecutionLogTable />
          </TabsContent>
        )}
      </Tabs>
    </div>
  );
}
