"use client";

import Link from "next/link";
import { ChevronRight, Mail, Send, Smartphone, type LucideIcon } from "lucide-react";
import { Card, CardContent } from "@/components/ui/card";
import { PageTitle } from "@/components/common/PageTitle";
import { ROUTES } from "@/lib/constants";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import type { CompanyModuleName } from "@/features/identity/modules/types/modules.types";

type Integration = {
  title: string;
  description: string;
  href: string;
  icon: LucideIcon;
  permission: string;
  module: CompanyModuleName;
};

const INTEGRATIONS: Integration[] = [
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

/** Conexões › Integrações: configurações de serviços externos ligados ao CRM. */
export default function ConnectionsIntegrationsPage() {
  const { can } = useAuthorization();
  const { isEnabled } = useActiveCompanyModules();
  const visible = INTEGRATIONS.filter((item) => can(item.permission) && isEnabled(item.module));

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="space-y-1">
        <PageTitle>Integrações</PageTitle>
        <p className="text-sm text-muted-foreground">Serviços externos conectados ao CRM.</p>
      </div>
      {visible.length === 0 ? (
        <p className="text-sm text-muted-foreground">
          Nenhuma integração disponível para o seu perfil.
        </p>
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {visible.map((item) => (
            <Link key={item.href} href={item.href} className="group">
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
          ))}
        </div>
      )}
    </div>
  );
}
