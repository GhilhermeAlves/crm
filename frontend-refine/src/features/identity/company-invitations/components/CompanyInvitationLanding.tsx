"use client";

import { useState, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { AlertTriangle, Building2, CheckCircle2, Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { INVITATION_STATUS_MESSAGE } from "@/features/identity/invitations/lib/invitation-errors";
import { loginWithGateway } from "@/lib/gateway-auth";
import { ROUTES } from "@/lib/constants";
import { CompanyInvitationService } from "../service";
import type { CompanyInvitationPreview } from "../types";
import { SEGMENT_LABEL, type HttpError } from "./invitationForm";
import { InvitationWizard } from "./InvitationWizard";

/**
 * Convite de criação de empresa (/convite-empresa/{token}). Pública: o convidado segue as
 * etapas do {@link InvitationWizard}. Especialidade, plano, limite de usuários e módulos vêm
 * fixos do convite: ele só vê (e pode pedir outros módulos a quem convidou).
 */
export function CompanyInvitationLanding({ token }: { token: string }) {
  const preview = useQuery({
    queryKey: ["company-invitation-preview", token],
    queryFn: () => CompanyInvitationService.preview(token),
    retry: false,
    refetchOnWindowFocus: false,
  });
  const [done, setDone] = useState(false);

  if (preview.isLoading) {
    return (
      <Centered icon={<Loader2 className="h-6 w-6 animate-spin" />} text="Carregando convite..." />
    );
  }
  if (preview.isError || !preview.data) {
    const status = (preview.error as HttpError)?.response?.status;
    return (
      <Centered
        icon={<AlertTriangle className="h-8 w-8 text-crm-warning" />}
        title="Convite inválido"
        text={
          status === 404
            ? "Este link de convite não é válido. Confira o link recebido."
            : "Não foi possível abrir o convite. Tente novamente em instantes."
        }
      />
    );
  }

  const data = preview.data;
  if (data.status !== "PENDING") {
    return (
      <Centered
        icon={<AlertTriangle className="h-8 w-8 text-crm-warning" />}
        title={INVITATION_STATUS_MESSAGE[data.status]}
        text="Se precisar de um novo convite, fale com quem enviou este convite."
      >
        {data.status === "ACCEPTED" && (
          <Button className="w-full" onClick={() => loginWithGateway(ROUTES.DASHBOARD)}>
            Entrar
          </Button>
        )}
      </Centered>
    );
  }

  if (done) {
    return (
      <Centered
        icon={<CheckCircle2 className="h-8 w-8 text-crm-success" />}
        title="Empresa criada"
        text="Sua empresa está pronta. Entre para começar a usar o CRM."
      >
        <Button className="w-full" onClick={() => loginWithGateway(ROUTES.DASHBOARD)}>
          Entrar no CRM
        </Button>
      </Centered>
    );
  }

  return (
    <div className="space-y-5">
      <Summary preview={data} />
      <InvitationWizard token={token} preview={data} onDone={() => setDone(true)} />
    </div>
  );
}

function Summary({ preview }: { preview: CompanyInvitationPreview }) {
  return (
    <div className="space-y-2 text-center">
      <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-full bg-crm-surface-bg">
        <Building2 className="h-5 w-5 text-crm-primary" />
      </div>
      <h1 className="text-xl font-semibold tracking-tight text-crm-text">
        Convite para criar sua empresa
      </h1>
      <p className="break-all text-sm font-medium text-crm-text">{preview.email}</p>
      <p className="text-sm text-crm-text-secondary">
        {SEGMENT_LABEL.get(preview.segment) ?? preview.segment} · até {preview.maxUsers} usuários
      </p>
    </div>
  );
}

export function Centered({
  icon,
  title,
  text,
  children,
}: {
  icon: ReactNode;
  title?: string;
  text: string;
  children?: ReactNode;
}) {
  return (
    <div className="flex flex-col items-center gap-3 py-6 text-center" role="status">
      <div className="text-crm-text-secondary">{icon}</div>
      {title && <h1 className="text-xl font-semibold text-crm-text">{title}</h1>}
      <p className="text-sm text-crm-text-secondary">{text}</p>
      {children && <div className="flex w-full flex-col gap-2 pt-2">{children}</div>}
    </div>
  );
}
