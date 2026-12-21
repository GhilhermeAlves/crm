"use client";

import { useState, type ReactNode } from "react";
import Link from "next/link";
import { useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, ExternalLink, KeyRound, Loader2, MailCheck } from "lucide-react";
import { ROUTES } from "@/lib/constants";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { InviteTemplateCard } from "@/features/masterdata/company/mail/InviteTemplateCard";
import { SenderNameCard } from "@/features/masterdata/company/mail/SenderNameCard";
import {
  companyMailKey,
  useCompanyMailSettings,
} from "@/features/masterdata/company/mail/useCompanyMailSettings";
import { useAgentsOverview, useLinkChannel } from "@/features/automation/agents/hooks/useAgents";
import { useFlows } from "@/features/communication/omnichannel/hooks/useFlows";
import {
  useCreateChannel,
  useUpdateChannel,
} from "@/features/communication/omnichannel/hooks/useOmnichannel";
import { WhatsAppConnectionCard } from "@/features/communication/omnichannel/whatsapp/WhatsAppConnectionCard";
import { readWabaId, writeWabaId } from "@/features/communication/omnichannel/utils/templates";
import {
  CHANNEL_STATUS_LABELS,
  type Channel,
  type ChannelProvider,
  type ChannelRequest,
  type ChannelStatus,
  type ChannelType,
} from "@/features/communication/omnichannel/types/omnichannel.types";
import {
  GmailLogo,
  InstagramLogo,
  MailServerLogo,
  WhatsAppLiteLogo,
  WhatsAppLogo,
} from "./ChannelLogos";

const NONE = "__none__";

type Option = {
  provider: ChannelProvider;
  title: string;
  description: string;
  logo: ReactNode;
};

const OPTIONS: Option[] = [
  {
    provider: "META_CLOUD",
    title: "WhatsApp Business",
    description: "API oficial da Meta (Cloud API), com modelos aprovados.",
    logo: <WhatsAppLogo className="h-10 w-10" />,
  },
  {
    provider: "EVOLUTION",
    title: "WhatsApp Lite",
    description: "Conecte o número lendo o QR code com o celular.",
    logo: <WhatsAppLiteLogo className="h-10 w-10" />,
  },
  {
    provider: "META_INSTAGRAM",
    title: "Instagram Direct",
    description: "Mensagens diretas da conta profissional.",
    logo: <InstagramLogo className="h-10 w-10" />,
  },
  {
    provider: "EMAIL_GMAIL",
    title: "Gmail",
    description: "Conta do Gmail, com passo a passo.",
    logo: <GmailLogo className="h-10 w-10" />,
  },
  {
    provider: "EMAIL_IMAP",
    title: "E-mail personalizado",
    description: "Qualquer servidor com IMAP e SMTP.",
    logo: <MailServerLogo className="h-10 w-10" />,
  },
];

const typeOf = (provider: ChannelProvider): ChannelType =>
  provider === "META_INSTAGRAM"
    ? "INSTAGRAM"
    : provider === "EMAIL_GMAIL" || provider === "EMAIL_IMAP"
      ? "EMAIL"
      : "WHATSAPP";

const isEmail = (provider: ChannelProvider) => typeOf(provider) === "EMAIL";
const usesToken = (provider: ChannelProvider) =>
  provider === "META_CLOUD" || provider === "META_INSTAGRAM";

function readEmailAddress(channel: Channel | null | undefined) {
  if (!channel) return "";
  try {
    return String(JSON.parse(channel.config || "{}").address ?? channel.externalId ?? "");
  } catch {
    return channel.externalId ?? "";
  }
}

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** Canal em edição; sem ele, o modal começa pela escolha do tipo. */
  channel?: Channel | null;
  /** Agente ligado ao canal (vem da tela de agentes). */
  agentProfileId?: string | null;
};

/** Modal "Adicionar canal": escolhe o tipo e configura credenciais, fluxo e agente. */
export function AddChannelDialog({ open, onOpenChange, channel, agentProfileId }: Props) {
  const editing = !!channel;
  const queryClient = useQueryClient();
  const [provider, setProvider] = useState<ChannelProvider | null>(channel?.provider ?? null);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      {/* Largura acompanha o conteúdo (escolha do tipo, QR ou formulário) e a altura cresce até 92% da tela. */}
      <DialogContent className="max-h-[92vh] w-[95vw] max-w-3xl overflow-y-auto sm:w-fit sm:min-w-[40rem]">
        <DialogHeader>
          <DialogTitle>{editing ? `Configurar ${channel?.name}` : "Adicionar canal"}</DialogTitle>
        </DialogHeader>
        {!provider ? (
          <div className="space-y-4">
            <div className="grid gap-3 sm:grid-cols-2">
              {OPTIONS.map((option) => (
                <OptionButton
                  key={option.provider}
                  title={option.title}
                  description={option.description}
                  logo={option.logo}
                  onClick={() => setProvider(option.provider)}
                />
              ))}
            </div>
          </div>
        ) : provider === "EVOLUTION" && !editing ? (
          <div className="space-y-3">
            <BackButton onClick={() => setProvider(null)} />
            <WhatsAppConnectionCard
              onConnected={() => {
                void queryClient.invalidateQueries({ queryKey: ["omnichannel", "channels"] });
                onOpenChange(false);
              }}
            />
          </div>
        ) : (
          <div className="space-y-6">
            <ChannelForm
              provider={provider}
              channel={channel ?? null}
              agentProfileId={agentProfileId ?? null}
              onBack={editing ? undefined : () => setProvider(null)}
              onDone={() => onOpenChange(false)}
            />
            {channel && <SenderInviteTemplate channel={channel} />}
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}

function OptionButton({
  title,
  description,
  logo,
  onClick,
}: {
  title: string;
  description: string;
  logo: ReactNode;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="flex items-start gap-3 rounded-xl border p-4 text-left transition hover:border-primary hover:bg-muted/40 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
    >
      <span className="shrink-0">{logo}</span>
      <span>
        <span className="block font-medium">{title}</span>
        <span className="block text-xs text-muted-foreground">{description}</span>
      </span>
    </button>
  );
}

function BackButton({ onClick }: { onClick: () => void }) {
  return (
    <Button type="button" variant="ghost" size="sm" onClick={onClick} className="-ml-2">
      <ArrowLeft className="mr-1 h-4 w-4" /> Voltar
    </Button>
  );
}

function Field({
  label,
  hint,
  children,
}: {
  label: string;
  hint?: ReactNode;
  children: ReactNode;
}) {
  return (
    <div className="space-y-1.5">
      <Label>{label}</Label>
      {children}
      {hint && <div className="text-xs text-muted-foreground">{hint}</div>}
    </div>
  );
}

type GmailStep = {
  title: string;
  details: string[];
  link?: { href: string; label: string };
  tip?: string;
};

const GMAIL_STEPS: GmailStep[] = [
  {
    title: "Ligue a verificação em duas etapas",
    details: [
      "Clique no botão abaixo. Vai abrir uma página do Google em outra aba.",
      "Se aparecer “A verificação em duas etapas está ativada”, já está pronto: pule para o passo 2.",
      "Se não estiver, clique em “Ativar” e siga o que o Google pedir (ele manda um código para o seu celular).",
    ],
    link: {
      href: "https://myaccount.google.com/signinoptions/twosv",
      label: "Abrir verificação em duas etapas",
    },
  },
  {
    title: "Crie a senha de app",
    details: [
      "Clique no botão abaixo. Se o Google pedir, entre de novo com a sua senha normal.",
      "No campo “Nome do app”, escreva CRM.",
      "Clique no botão azul “Criar”.",
    ],
    link: { href: "https://myaccount.google.com/apppasswords", label: "Criar senha de app" },
    tip: "Se aparecer “A configuração que você procura não está disponível”, volte ao passo 1: a verificação em duas etapas ainda está desligada.",
  },
  {
    title: "Copie as 16 letras",
    details: [
      "O Google mostra uma caixa amarela com 16 letras, assim: abcd efgh ijkl mnop.",
      "Selecione as letras e copie (Ctrl+C). Os espaços não atrapalham: o sistema tira sozinho.",
    ],
    tip: "Essa caixa só aparece uma vez. Se fechar sem copiar, é só criar outra senha de app.",
  },
  {
    title: "Cole aqui e salve",
    details: [
      "Volte para esta tela.",
      "Em “E-mail”, escreva o endereço do Gmail (o mesmo da conta onde criou a senha).",
      "Em “Senha de app”, cole as 16 letras (Ctrl+V) e clique em Salvar.",
    ],
  },
];

/** Passo a passo do Gmail: a senha do login não funciona, só a senha de app. */
function GmailSteps() {
  return (
    <div className="space-y-3 rounded-md border border-sky-200 bg-sky-50 p-3 text-sm dark:border-sky-900 dark:bg-sky-950/30">
      <div>
        <p className="font-medium">Como conectar o Gmail em 4 passos</p>
        <p className="text-xs text-muted-foreground">
          Por segurança, o Google não deixa usar a senha que você usa para entrar no Gmail. Ele cria
          uma senha especial só para o CRM, chamada “senha de app”. Leva uns 2 minutos.
        </p>
      </div>
      <ol className="space-y-3">
        {GMAIL_STEPS.map((step, index) => (
          <li key={step.title} className="flex gap-2.5">
            <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-sky-600 text-xs font-semibold text-white">
              {index + 1}
            </span>
            <div className="min-w-0 space-y-1.5">
              <p className="font-medium">{step.title}</p>
              <ul className="list-disc space-y-0.5 pl-4 text-xs text-muted-foreground">
                {step.details.map((detail) => (
                  <li key={detail}>{detail}</li>
                ))}
              </ul>
              {step.link && (
                <Button asChild variant="outline" size="sm" className="h-7 gap-1.5">
                  <a href={step.link.href} target="_blank" rel="noopener noreferrer">
                    {step.link.label}
                    <ExternalLink className="h-3 w-3" />
                  </a>
                </Button>
              )}
              {step.tip && (
                <p className="rounded bg-amber-50 px-2 py-1 text-xs text-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
                  Dica: {step.tip}
                </p>
              )}
            </div>
          </li>
        ))}
      </ol>
    </div>
  );
}

type FormProps = {
  provider: ChannelProvider;
  channel: Channel | null;
  agentProfileId: string | null;
  onBack?: () => void;
  onDone: () => void;
};

function ChannelForm({ provider, channel, agentProfileId, onBack, onDone }: FormProps) {
  const { can } = useAuthorization();
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const companyId = user?.companyId ?? null;
  const canAgents = can("ai:agent-config");
  // A conta de envio é da empresa: só quem pode alterá-la escolhe qual e-mail envia.
  const canSystemMail = can("company:update");
  const { data: systemMail } = useCompanyMailSettings(
    companyId,
    canSystemMail && isEmail(provider),
  );
  const isSender = !!channel && systemMail?.sourceChannelId === channel.id;
  const createChannel = useCreateChannel();
  const updateChannel = useUpdateChannel();
  const linkChannel = useLinkChannel();
  const { data: flows } = useFlows();
  const { data: agentsOverview } = useAgentsOverview(canAgents);

  const email = isEmail(provider);
  const [name, setName] = useState(channel?.name ?? "");
  const [externalId, setExternalId] = useState(email ? "" : (channel?.externalId ?? ""));
  const [wabaId, setWabaId] = useState(readWabaId(channel?.config));
  const [token, setToken] = useState("");
  const [address, setAddress] = useState(readEmailAddress(channel));
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [imapHost, setImapHost] = useState("");
  const [imapPort, setImapPort] = useState("993");
  const [smtpHost, setSmtpHost] = useState("");
  const [smtpPort, setSmtpPort] = useState("587");
  const [botFlowId, setBotFlowId] = useState(channel?.botFlowId ?? NONE);
  const [agentId, setAgentId] = useState(agentProfileId ?? NONE);
  const [ignoreGroups, setIgnoreGroups] = useState(channel?.ignoreGroups ?? true);
  const [status, setStatus] = useState<ChannelStatus>(channel?.status ?? "ACTIVE");
  const [useForSystemMail, setUseForSystemMail] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const saving = createChannel.isPending || updateChannel.isPending || linkChannel.isPending;
  const legacyToken = !!channel && usesToken(provider) && !channel.encryptedCredentials;

  const validate = (): string | null => {
    if (!name.trim()) return "Informe o nome do canal.";
    if (email) {
      if (!/^\S+@\S+\.\S+$/.test(address.trim())) return "Informe um e-mail válido.";
      if (!channel && !password.trim()) return "Informe a senha da conta.";
      if (provider === "EMAIL_IMAP" && password.trim() && (!imapHost.trim() || !smtpHost.trim()))
        return "Informe os servidores IMAP e SMTP.";
      return null;
    }
    if (!externalId.trim()) return "Informe o identificador do canal.";
    if (provider === "META_CLOUD" && wabaId.trim() && !/^\d{5,30}$/.test(wabaId.trim()))
      return t("channel.wabaInvalid");
    if (!channel && usesToken(provider) && !token.trim()) return "Cole o token de acesso.";
    return null;
  };

  const submit = async () => {
    const problem = validate();
    setError(problem);
    if (problem) return;

    const request: ChannelRequest = {
      name: name.trim(),
      type: typeOf(provider),
      provider,
      externalId: email ? undefined : externalId.trim(),
      config:
        provider === "META_CLOUD"
          ? writeWabaId(channel?.config ?? undefined, wabaId)
          : (channel?.config ?? undefined),
      secretsRef: channel?.secretsRef ?? undefined,
      status,
      ignoreGroups,
      credentials: token.trim() || undefined,
      botFlowId: botFlowId === NONE ? null : botFlowId,
      email: email
        ? {
            address: address.trim(),
            username: username.trim() || undefined,
            password:
              (provider === "EMAIL_GMAIL" ? password.replace(/\s+/g, "") : password) || undefined,
            imapHost: provider === "EMAIL_IMAP" ? imapHost.trim() : undefined,
            imapPort: provider === "EMAIL_IMAP" ? Number(imapPort) || undefined : undefined,
            smtpHost: provider === "EMAIL_IMAP" ? smtpHost.trim() : undefined,
            smtpPort: provider === "EMAIL_IMAP" ? Number(smtpPort) || undefined : undefined,
            useForSystemMail: useForSystemMail || undefined,
          }
        : undefined,
    };

    try {
      const saved = channel
        ? await updateChannel.mutateAsync({ id: channel.id, data: request })
        : await createChannel.mutateAsync(request);
      const nextAgent = agentId === NONE ? null : agentId;
      if (canAgents && saved?.id && nextAgent !== agentProfileId) {
        await linkChannel.mutateAsync({ channelId: saved.id, agentProfileId: nextAgent });
      }
      if (email) {
        void queryClient.invalidateQueries({ queryKey: companyMailKey(companyId) });
        void queryClient.invalidateQueries({ queryKey: ["company-mail-status", companyId] });
      }
      onDone();
    } catch (e) {
      // O hook já mostrou o aviso; o modal fica aberto para corrigir.
      setError(
        (e as { response?: { data?: { message?: string } } })?.response?.data?.message ??
          (e as Error)?.message ??
          "Não foi possível salvar o canal.",
      );
    }
  };

  const option = OPTIONS.find((o) => o.provider === provider);

  return (
    <form
      className="space-y-4"
      onSubmit={(e) => {
        e.preventDefault();
        void submit();
      }}
    >
      {onBack && <BackButton onClick={onBack} />}
      {option && (
        <div className="flex items-center gap-3 rounded-lg bg-muted/40 p-3">
          {option.logo}
          <div>
            <p className="font-medium">{option.title}</p>
            <p className="text-xs text-muted-foreground">{option.description}</p>
          </div>
        </div>
      )}

      <Field label="Nome">
        <Input
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="Ex.: Atendimento"
          maxLength={120}
        />
      </Field>

      {!email && (
        <Field
          label={
            provider === "META_CLOUD"
              ? "Phone number ID (Meta)"
              : provider === "META_INSTAGRAM"
                ? "ID da conta profissional do Instagram"
                : "Instância"
          }
        >
          <Input value={externalId} onChange={(e) => setExternalId(e.target.value)} />
        </Field>
      )}

      {provider === "META_CLOUD" && (
        <Field label={t("channel.waba")} hint={t("channel.wabaHint")}>
          <Input inputMode="numeric" value={wabaId} onChange={(e) => setWabaId(e.target.value)} />
        </Field>
      )}

      {usesToken(provider) && (
        <Field
          label="Token de acesso"
          hint={
            channel?.encryptedCredentials
              ? "Já cadastrado e guardado cifrado. Deixe em branco para manter."
              : "Guardado cifrado. Depois de salvo, não aparece de novo."
          }
        >
          <Input
            type="password"
            autoComplete="off"
            value={token}
            onChange={(e) => setToken(e.target.value)}
            placeholder={channel?.encryptedCredentials ? "••••••••" : "EAAG..."}
          />
        </Field>
      )}

      {legacyToken && (
        <p className="flex items-start gap-2 rounded-md border border-amber-300 bg-amber-50 p-2 text-xs text-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
          <KeyRound className="mt-0.5 h-3.5 w-3.5 shrink-0" />
          Este canal ainda usa o token do servidor
          {channel?.secretsRef ? ` (${channel.secretsRef})` : ""}. Cole o token aqui para guardá-lo
          cifrado neste canal.
        </p>
      )}

      {email && (
        <div className="space-y-4">
          {provider === "EMAIL_GMAIL" && !channel && <GmailSteps />}
          <Field label="E-mail">
            <Input
              type="email"
              value={address}
              onChange={(e) => setAddress(e.target.value)}
              placeholder="contato@empresa.com.br"
            />
          </Field>
          {provider === "EMAIL_IMAP" && (
            <Field label="Usuário" hint="Em branco, usa o próprio e-mail.">
              <Input value={username} onChange={(e) => setUsername(e.target.value)} />
            </Field>
          )}
          <Field
            label={provider === "EMAIL_GMAIL" ? "Senha de app" : "Senha"}
            hint={
              provider === "EMAIL_GMAIL"
                ? "Cole as 16 letras do passo 3. Não é a senha que você usa para entrar no Gmail."
                : channel
                  ? "Deixe em branco para manter a senha atual."
                  : undefined
            }
          >
            <Input
              type="password"
              autoComplete="new-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder={channel ? "••••••••" : undefined}
            />
          </Field>
          {provider === "EMAIL_IMAP" && (
            <div className="grid gap-3 sm:grid-cols-[1fr_6rem]">
              <Field label="Servidor IMAP">
                <Input
                  value={imapHost}
                  onChange={(e) => setImapHost(e.target.value)}
                  placeholder="imap.empresa.com.br"
                />
              </Field>
              <Field label="Porta">
                <Input
                  inputMode="numeric"
                  value={imapPort}
                  onChange={(e) => setImapPort(e.target.value)}
                />
              </Field>
              <Field label="Servidor SMTP">
                <Input
                  value={smtpHost}
                  onChange={(e) => setSmtpHost(e.target.value)}
                  placeholder="smtp.empresa.com.br"
                />
              </Field>
              <Field label="Porta">
                <Input
                  inputMode="numeric"
                  value={smtpPort}
                  onChange={(e) => setSmtpPort(e.target.value)}
                />
              </Field>
            </div>
          )}
          <p className="text-xs text-muted-foreground">
            Ao salvar, testamos o login no IMAP e no SMTP. O recebimento de e-mails nas Conversas
            chega numa próxima etapa.
          </p>
          {canSystemMail && (
            <SystemMailChoice
              isSender={isSender}
              firstAccount={systemMail ? !systemMail.configured : false}
              currentSender={systemMail?.configured ? systemMail.email : null}
              checked={useForSystemMail}
              onCheckedChange={setUseForSystemMail}
            />
          )}
        </div>
      )}

      <div className="space-y-4 border-t pt-4">
        <p className="text-sm font-medium">Atendimento do canal</p>
        <Field label="Fluxo do bot">
          <div className="flex items-center gap-2">
            <Select value={botFlowId} onValueChange={setBotFlowId}>
              <SelectTrigger className="flex-1">
                <SelectValue placeholder="Nenhum" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={NONE}>Nenhum</SelectItem>
                {(flows ?? []).map((flow) => (
                  <SelectItem key={flow.id} value={flow.id}>
                    {flow.name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <Link
              href={ROUTES.SETTINGS_ATTENDANCE}
              className="inline-flex shrink-0 items-center gap-1 text-xs text-primary hover:underline"
              title="Gerenciar fluxos de atendimento"
            >
              Gerenciar fluxos
              <ExternalLink className="h-3 w-3" />
            </Link>
          </div>
        </Field>
        {canAgents && (
          <Field label="Agente de IA">
            <Select value={agentId} onValueChange={setAgentId}>
              <SelectTrigger>
                <SelectValue placeholder="Agente padrão" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={NONE}>Agente padrão da empresa</SelectItem>
                {(agentsOverview?.agents ?? []).map((agent) => (
                  <SelectItem key={agent.id} value={agent.id}>
                    {agent.name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </Field>
        )}
        {botFlowId !== NONE && (
          <p
            role="note"
            className="rounded-md border bg-muted/40 p-2 text-xs text-muted-foreground"
          >
            O fluxo atende primeiro. Enquanto ele estiver rodando, o agente de IA não responde. A IA
            assume quando o fluxo chega em &quot;Devolver para a IA&quot; ou termina sem passar a
            conversa para um setor ou responsável, já com os dados que o fluxo coletou.
          </p>
        )}
        {provider === "EVOLUTION" && (
          <div className="flex items-center justify-between gap-4">
            <div>
              <Label>Ignorar grupos</Label>
              <p className="text-xs text-muted-foreground">
                Desligado, as mensagens de grupo aparecem nas Conversas. A IA, os fluxos e os
                follow-ups nunca respondem em grupo.
              </p>
            </div>
            <Switch checked={ignoreGroups} onCheckedChange={setIgnoreGroups} />
          </div>
        )}
        {channel && (
          <Field label="Status">
            <Select value={status} onValueChange={(v) => setStatus(v as ChannelStatus)}>
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {(Object.keys(CHANNEL_STATUS_LABELS) as ChannelStatus[]).map((s) => (
                  <SelectItem key={s} value={s}>
                    {CHANNEL_STATUS_LABELS[s]}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </Field>
        )}
      </div>

      {error && (
        <p role="alert" className={cn("text-sm text-destructive")}>
          {error}
        </p>
      )}

      <div className="flex justify-end gap-2">
        <Button type="submit" disabled={saving}>
          {saving && <Loader2 className="mr-1 h-4 w-4 animate-spin" />}
          {saving && email ? "Testando conexão…" : saving ? "Salvando…" : "Salvar"}
        </Button>
      </div>
    </form>
  );
}

/** No e-mail que envia, o modelo do convite fica junto da configuração do canal. */
function SenderInviteTemplate({ channel }: { channel: Channel }) {
  const { can } = useAuthorization();
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const allowed = can("company:update") && isEmail(channel.provider);
  const { data } = useCompanyMailSettings(companyId, allowed);
  if (!allowed || !companyId || data?.sourceChannelId !== channel.id) return null;
  return (
    <div className="space-y-4">
      <SenderNameCard companyId={companyId} />
      <InviteTemplateCard companyId={companyId} />
    </div>
  );
}

/** Qual e-mail conectado envia os convites e formulários da empresa. */
function SystemMailChoice({
  isSender,
  firstAccount,
  currentSender,
  checked,
  onCheckedChange,
}: {
  isSender: boolean;
  firstAccount: boolean;
  currentSender: string | null;
  checked: boolean;
  onCheckedChange: (checked: boolean) => void;
}) {
  if (isSender) {
    return (
      <p className="flex items-start gap-2 rounded-md border bg-muted/40 p-2 text-xs">
        <MailCheck className="mt-0.5 h-3.5 w-3.5 shrink-0 text-primary" />
        Este e-mail envia os convites e os formulários da empresa. O modelo do convite fica logo
        abaixo.
      </p>
    );
  }
  if (firstAccount) {
    return (
      <p className="flex items-start gap-2 rounded-md border bg-muted/40 p-2 text-xs">
        <MailCheck className="mt-0.5 h-3.5 w-3.5 shrink-0 text-primary" />
        Como é o primeiro e-mail da empresa, ele também vai enviar os convites e os formulários.
      </p>
    );
  }
  return (
    <div className="flex items-center justify-between gap-4">
      <div>
        <Label htmlFor="use-for-system-mail">Usar para enviar convites e formulários</Label>
        <p className="text-xs text-muted-foreground">
          {currentSender
            ? `Hoje eles saem de ${currentSender}.`
            : "Os convites e formulários passam a sair deste e-mail."}
        </p>
      </div>
      <Switch id="use-for-system-mail" checked={checked} onCheckedChange={onCheckedChange} />
    </div>
  );
}
