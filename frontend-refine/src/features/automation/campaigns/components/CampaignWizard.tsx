"use client";

import { useMemo, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { isAxiosError } from "axios";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import {
  useCreateCampaign,
  useAttachChannel,
  useTemplates,
  useUpdateCampaign,
  useCampaignEmailPreview,
} from "@/features/automation/campaigns/hooks/useCampaigns";
import { useAgentsOverview } from "@/features/automation/agents/hooks/useAgents";
import { useCompanyMailStatus } from "@/features/masterdata/company/mail/useCompanyMailStatus";
import { useChannels } from "@/features/communication/omnichannel/hooks/useOmnichannel";
import { PageTitle } from "@/components/common/PageTitle";
import { ContactPicker } from "./ContactPicker";
import { EmailSamples, type EmailSample } from "./EmailSamples";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { DateInput } from "@/components/ui/date-input";
import { ROUTES } from "@/lib/constants";
import type { AudienceType, Campaign } from "@/features/automation/campaigns/types/campaign.types";

const STEPS = ["Informações", "Público", "Canal", "Mensagem", "Agendamento", "Revisão"];

type WizardState = {
  name: string;
  description: string;
  audienceType: AudienceType;
  contactIds: string[];
  channelType: "WHATSAPP" | "EMAIL";
  providerChannelId: string;
  templateId: string;
  agentProfileId: string;
  objective: string;
  samples: EmailSample[];
  /** Amostras já vistas para o agente e o objetivo atuais (o backend exige antes de agendar). */
  previewed: boolean;
  newTemplateName: string;
  newTemplateBody: string;
  mode: "now" | "scheduled";
  scheduledAt: string;
};

const initialState: WizardState = {
  name: "",
  description: "",
  audienceType: "CONTACTS",
  contactIds: [],
  channelType: "WHATSAPP",
  providerChannelId: "",
  templateId: "",
  agentProfileId: "",
  objective: "",
  samples: [],
  previewed: false,
  newTemplateName: "",
  newTemplateBody: "",
  mode: "now",
  scheduledAt: "",
};

function selectedIdsOf(criteria: string | null): string[] {
  if (!criteria) return [];
  try {
    const ids = (JSON.parse(criteria) as { contactIds?: unknown }).contactIds;
    return Array.isArray(ids) ? ids.filter((id): id is string => typeof id === "string") : [];
  } catch {
    return [];
  }
}

// datetime-local espera "AAAA-MM-DDTHH:mm" no horário local.
function toLocalInput(value: string): string {
  const d = new Date(value);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function stateFrom(campaign: Campaign): WizardState {
  return {
    ...initialState,
    name: campaign.name,
    description: campaign.description ?? "",
    audienceType: campaign.audienceType,
    contactIds:
      campaign.audienceType === "SELECTED" ? selectedIdsOf(campaign.audienceCriteria) : [],
    channelType: campaign.channelType === "EMAIL" ? "EMAIL" : "WHATSAPP",
    providerChannelId: campaign.providerChannelId ?? "",
    templateId: campaign.templateId ?? "",
    agentProfileId: campaign.agentProfileId ?? "",
    objective: campaign.objective ?? "",
    previewed: Boolean(campaign.previewedAt),
    mode: campaign.scheduledAt && campaign.status === "SCHEDULED" ? "scheduled" : "now",
    scheduledAt: campaign.scheduledAt ? toLocalInput(campaign.scheduledAt) : "",
  };
}

const AUDIENCE_LABEL: Record<AudienceType, string> = {
  CONTACTS: "Todos os contatos com telefone",
  LEADS: "Leads (via contato vinculado)",
  SELECTED: "Contatos selecionados",
};

// Mostra o motivo enviado pelo backend em vez do genérico "Request failed with status code 400".
function apiErrorMessage(e: unknown): string {
  if (isAxiosError<{ message?: string }>(e) && e.response?.data?.message) {
    return e.response.data.message;
  }
  return "Erro ao criar campanha. Tente novamente.";
}

const MAIL_MISSING = "Configure o e-mail da empresa em Configurações → E-mail";

// O backend responde 400 "Configure o e-mail da empresa." quando falta a conta SMTP.
const isMailMissing = (message: string | null) =>
  !!message && message.toLowerCase().includes("configure o e-mail da empresa");

type CampaignWizardProps = {
  /** Campanha existente: o assistente abre preenchido e salva as alterações. */
  campaign?: Campaign;
};

/** Assistente de criação e edição de campanha. */
export function CampaignWizard({ campaign: editing }: CampaignWizardProps) {
  const router = useRouter();
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;

  const [step, setStep] = useState(0);
  const [state, setState] = useState<WizardState>(() =>
    editing ? stateFrom(editing) : initialState,
  );
  const [createdCampaign, setCreatedCampaign] = useState<Campaign | null>(editing ?? null);
  const [error, setError] = useState<string | null>(null);

  const createMutation = useCreateCampaign(companyId);
  const updateMutation = useUpdateCampaign(companyId);
  const attachChannelMutation = useAttachChannel(companyId);
  const { data: templatesData } = useTemplates(companyId);
  const { data: channelsData } = useChannels();
  const previewMutation = useCampaignEmailPreview(companyId);
  const { data: agentsData } = useAgentsOverview();
  const { data: mailConfigured } = useCompanyMailStatus(companyId);
  const isEmail = state.channelType === "EMAIL";

  const activeChannels = useMemo(
    () => (channelsData || []).filter((c) => c.status === "ACTIVE"),
    [channelsData],
  );
  const templates = templatesData?.content ?? [];
  // Agentes de e-mail primeiro (categoria comparada solta: o tipo ainda não a lista).
  const agents = useMemo(() => {
    const list = (agentsData?.agents ?? []).filter((a) => a.active !== false);
    const isMail = (a: { category: string }) => String(a.category) === "EMAIL";
    return [...list.filter(isMail), ...list.filter((a) => !isMail(a))];
  }, [agentsData]);

  const update = (partial: Partial<WizardState>) => setState((s) => ({ ...s, ...partial }));
  // Mudou agente ou objetivo: as amostras antigas não valem mais.
  const updateEmailBrief = (partial: { agentProfileId?: string; objective?: string }) =>
    update({ ...partial, samples: [], previewed: false });

  const validateStep = (): string | null => {
    switch (step) {
      case 0:
        if (!state.name.trim()) return "Informe o nome da campanha.";
        return null;
      case 1:
        if (!["CONTACTS", "LEADS", "SELECTED"].includes(state.audienceType)) {
          return "Selecione o público.";
        }
        if (state.audienceType === "SELECTED" && state.contactIds.length === 0) {
          return "Selecione ao menos um contato.";
        }
        return null;
      case 2:
        if (isEmail) return mailConfigured === false ? MAIL_MISSING : null;
        if (!state.providerChannelId) return "Selecione um canal ativo.";
        return null;
      case 3:
        if (isEmail) {
          if (!state.agentProfileId) return "Escolha o agente que escreve.";
          if (!state.objective.trim()) return "Informe o objetivo do e-mail.";
          if (!state.previewed) return "Veja as amostras dos e-mails antes de avançar.";
          return null;
        }
        if (state.templateId === "__new__") {
          if (!state.newTemplateName.trim()) return "Informe o nome do novo template.";
          if (!state.newTemplateBody.trim()) return "Informe o conteúdo da mensagem.";
        } else if (!state.templateId) {
          return "Selecione um template.";
        }
        return null;
      case 4:
        if (state.mode === "scheduled" && !state.scheduledAt) {
          return "Informe a data e hora do agendamento.";
        }
        if (state.mode === "scheduled" && new Date(state.scheduledAt).getTime() <= Date.now()) {
          return "A data de agendamento deve estar no futuro.";
        }
        return null;
      default:
        return null;
    }
  };

  // Cria a campanha (ou atualiza a existente) com o que já foi preenchido.
  const ensureCampaign = async (): Promise<Campaign> => {
    const audienceCriteria =
      state.audienceType === "SELECTED"
        ? JSON.stringify({ contactIds: state.contactIds })
        : undefined;
    let campaign = createdCampaign;
    if (!campaign) {
      campaign = await createMutation.mutateAsync({
        name: state.name,
        description: state.description || undefined,
        audienceType: state.audienceType,
        audienceCriteria,
      });
      setCreatedCampaign(campaign);
    } else {
      await updateMutation.mutateAsync({
        id: campaign.id,
        data: {
          name: state.name,
          description: state.description,
          audienceType: state.audienceType,
          audienceCriteria,
        },
      });
    }
    return campaign;
  };

  const handleSamples = async () => {
    setError(null);
    if (!state.agentProfileId) return setError("Escolha o agente que escreve.");
    if (!state.objective.trim()) return setError("Informe o objetivo do e-mail.");
    try {
      const campaign = await ensureCampaign();
      await attachChannelMutation.mutateAsync({
        id: campaign.id,
        data: {
          channelType: "EMAIL",
          agentProfileId: state.agentProfileId,
          objective: state.objective,
        },
      });
      const samples = await previewMutation.mutateAsync(campaign.id);
      update({ samples, previewed: samples.length > 0 });
    } catch (e) {
      setError(apiErrorMessage(e));
    }
  };

  const handleFinish = async () => {
    setError(null);
    try {
      const campaign = await ensureCampaign();

      let templateId = state.templateId;
      if (!isEmail && templateId === "__new__") {
        const template =
          await import("@/features/automation/campaigns/services/campaign.service").then((m) =>
            m.TemplateService.create(companyId as string, {
              name: state.newTemplateName,
              channelType: "WHATSAPP",
              body: state.newTemplateBody,
            }),
          );
        templateId = template.id;
      }

      // E-mail já foi vinculado ao ver as amostras; vincular de novo zeraria a pré-visualização.
      if (!isEmail) {
        await attachChannelMutation.mutateAsync({
          id: campaign.id,
          data: {
            channelType: "WHATSAPP",
            providerChannelId: state.providerChannelId,
            templateId,
          },
        });
      }

      if (state.mode === "scheduled") {
        const { CampaignService } =
          await import("@/features/automation/campaigns/services/campaign.service");
        await CampaignService.schedule(companyId as string, campaign.id, {
          // Horário local de Brasília, sem "Z": o backend grava LocalDateTime no fuso do sistema.
          scheduledAt:
            state.scheduledAt.length === 16 ? `${state.scheduledAt}:00` : state.scheduledAt,
        });
      } else {
        const { CampaignService } =
          await import("@/features/automation/campaigns/services/campaign.service");
        await CampaignService.executeNow(companyId as string, campaign.id);
      }

      router.push(`${ROUTES.CAMPAIGNS}/${campaign.id}`);
    } catch (e) {
      setError(apiErrorMessage(e));
    }
  };

  const next = async () => {
    const validationError = validateStep();
    if (validationError) {
      setError(validationError);
      return;
    }
    setError(null);

    setStep((s) => Math.min(s + 1, STEPS.length - 1));
  };

  const back = () => {
    setError(null);
    setStep((s) => Math.max(0, s - 1));
  };

  const busy =
    createMutation.isPending ||
    updateMutation.isPending ||
    attachChannelMutation.isPending ||
    previewMutation.isPending;

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <PageTitle>{editing ? "Editar Campanha" : "Nova Campanha"}</PageTitle>

      <ol className="flex flex-wrap gap-2 text-sm" aria-label="Etapas">
        {STEPS.map((label, i) => (
          <li
            key={label}
            className={`rounded-full px-3 py-1 ${
              i === step
                ? "bg-primary text-primary-foreground"
                : i < step
                  ? "bg-muted text-muted-foreground"
                  : "border text-muted-foreground"
            }`}
          >
            {i + 1}. {label}
          </li>
        ))}
      </ol>

      <div className="space-y-4 rounded-md border p-6">
        {step === 0 && (
          <>
            <div className="space-y-2">
              <Label htmlFor="name">Nome</Label>
              <Input
                id="name"
                value={state.name}
                onChange={(e) => update({ name: e.target.value })}
                placeholder="Ex.: Black Friday — Clientes Ativos"
              />
            </div>
            <div className="space-y-2">
              <Label htmlFor="description">Descrição</Label>
              <Textarea
                id="description"
                value={state.description}
                onChange={(e) => update({ description: e.target.value })}
                placeholder="Objetivo da campanha (opcional)"
              />
            </div>
          </>
        )}

        {step === 1 && (
          <div className="space-y-3" role="radiogroup" aria-label="Público da campanha">
            <label className="flex items-center space-x-2 text-sm">
              <input
                type="radio"
                name="audienceType"
                value="CONTACTS"
                checked={state.audienceType === "CONTACTS"}
                onChange={() => update({ audienceType: "CONTACTS" })}
              />
              <span>Todos os contatos com telefone</span>
            </label>
            <label className="flex items-center space-x-2 text-sm">
              <input
                type="radio"
                name="audienceType"
                value="LEADS"
                checked={state.audienceType === "LEADS"}
                onChange={() => update({ audienceType: "LEADS" })}
              />
              <span>Leads (via contato vinculado)</span>
            </label>
            <label className="flex items-center space-x-2 text-sm">
              <input
                type="radio"
                name="audienceType"
                value="SELECTED"
                checked={state.audienceType === "SELECTED"}
                onChange={() => update({ audienceType: "SELECTED" })}
              />
              <span>Escolher os contatos</span>
            </label>
            {state.audienceType === "SELECTED" && (
              <ContactPicker
                companyId={companyId}
                selected={state.contactIds}
                onChange={(contactIds) => update({ contactIds })}
              />
            )}
          </div>
        )}

        {step === 2 && (
          <div className="space-y-4">
            <div className="space-y-2" role="radiogroup" aria-label="Tipo de canal">
              <Label>Por onde enviar?</Label>
              <label className="flex items-center space-x-2 text-sm">
                <input
                  type="radio"
                  name="channelType"
                  value="WHATSAPP"
                  checked={!isEmail}
                  onChange={() => update({ channelType: "WHATSAPP" })}
                />
                <span>WhatsApp</span>
              </label>
              <label className="flex items-center space-x-2 text-sm">
                <input
                  type="radio"
                  name="channelType"
                  value="EMAIL"
                  checked={isEmail}
                  onChange={() => update({ channelType: "EMAIL" })}
                />
                <span>E-mail</span>
              </label>
            </div>
            {isEmail ? (
              <p className="text-sm text-muted-foreground">
                Os e-mails saem pela conta de e-mail da empresa.{" "}
                <Link href={ROUTES.SETTINGS_EMAIL} className="font-medium underline">
                  Ver configurações de e-mail
                </Link>
                .
                {mailConfigured === false && (
                  <span className="mt-2 block text-destructive">{MAIL_MISSING}</span>
                )}
              </p>
            ) : (
              <div className="space-y-2">
                <Label>Canal WhatsApp</Label>
                <Select
                  value={state.providerChannelId}
                  onValueChange={(v) => update({ providerChannelId: v })}
                >
                  <SelectTrigger aria-label="Selecionar canal">
                    <SelectValue placeholder="Selecione um canal ativo" />
                  </SelectTrigger>
                  <SelectContent>
                    {activeChannels.map((channel) => (
                      <SelectItem key={channel.id} value={channel.id}>
                        {channel.name} ({channel.externalId ?? "sem número"})
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                {activeChannels.length === 0 && (
                  <p className="text-sm text-muted-foreground">
                    Nenhum canal ativo. Cadastre um canal em Comunicação → Canais.
                  </p>
                )}
              </div>
            )}
          </div>
        )}

        {step === 3 && isEmail && (
          <div className="space-y-4">
            <div className="space-y-2">
              <Label>Agente que escreve</Label>
              <Select
                value={state.agentProfileId}
                onValueChange={(v) => updateEmailBrief({ agentProfileId: v })}
              >
                <SelectTrigger aria-label="Selecionar agente">
                  <SelectValue placeholder="Selecione o agente" />
                </SelectTrigger>
                <SelectContent>
                  {agents.map((a) => (
                    <SelectItem key={a.id} value={a.id}>
                      {a.name}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-2">
              <Label htmlFor="email-objective">Objetivo</Label>
              <Textarea
                id="email-objective"
                rows={3}
                value={state.objective}
                onChange={(e) => updateEmailBrief({ objective: e.target.value })}
                placeholder="Ex.: convidar para o kit de fim de ano com 10% até 15/12"
              />
            </div>
            <Button
              type="button"
              variant="outline"
              onClick={handleSamples}
              disabled={busy || !state.agentProfileId || !state.objective.trim()}
            >
              {previewMutation.isPending ? "Gerando..." : "Ver 3 amostras"}
            </Button>
            {state.samples.length > 0 ? (
              <EmailSamples samples={state.samples} />
            ) : (
              state.previewed && (
                <p className="text-sm text-muted-foreground">
                  Amostras já vistas. Mude o agente ou o objetivo para ver outras.
                </p>
              )
            )}
          </div>
        )}

        {step === 3 && !isEmail && (
          <div className="space-y-4">
            <div className="space-y-2">
              <Label>Template</Label>
              <Select value={state.templateId} onValueChange={(v) => update({ templateId: v })}>
                <SelectTrigger aria-label="Selecionar template">
                  <SelectValue placeholder="Selecione ou crie um template" />
                </SelectTrigger>
                <SelectContent>
                  {templates.map((t) => (
                    <SelectItem key={t.id} value={t.id}>
                      {t.name} (v{t.version})
                    </SelectItem>
                  ))}
                  <SelectItem value="__new__">+ Criar novo template</SelectItem>
                </SelectContent>
              </Select>
            </div>
            {state.templateId === "__new__" && (
              <>
                <div className="space-y-2">
                  <Label htmlFor="tpl-name">Nome do template</Label>
                  <Input
                    id="tpl-name"
                    value={state.newTemplateName}
                    onChange={(e) => update({ newTemplateName: e.target.value })}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="tpl-body">Mensagem (variáveis: {"{{nome}}"})</Label>
                  <Textarea
                    id="tpl-body"
                    rows={4}
                    value={state.newTemplateBody}
                    onChange={(e) => update({ newTemplateBody: e.target.value })}
                    placeholder="Olá {{primeiroNome}}, temos novidades para você!"
                  />
                </div>
              </>
            )}
          </div>
        )}

        {step === 4 && (
          <div className="space-y-4">
            <div className="space-y-3" role="radiogroup" aria-label="Modo de execução">
              <Label>Quando executar?</Label>
              <label className="flex items-center space-x-2 text-sm">
                <input
                  type="radio"
                  name="executionMode"
                  value="now"
                  checked={state.mode === "now"}
                  onChange={() => update({ mode: "now" })}
                />
                <span>Executar agora</span>
              </label>
              <label className="flex items-center space-x-2 text-sm">
                <input
                  type="radio"
                  name="executionMode"
                  value="scheduled"
                  checked={state.mode === "scheduled"}
                  onChange={() => update({ mode: "scheduled" })}
                />
                <span>Agendar</span>
              </label>
            </div>
            {state.mode === "scheduled" && (
              <div className="space-y-2">
                <Label htmlFor="schedule-at">Data e hora</Label>
                <DateInput
                  id="schedule-at"
                  type="datetime-local"
                  value={state.scheduledAt}
                  onChange={(e) => update({ scheduledAt: e.target.value })}
                />
              </div>
            )}
          </div>
        )}

        {step === 5 && (
          <dl className="space-y-2 text-sm">
            <div>
              <dt className="inline font-medium">Nome: </dt>
              <dd className="inline">{state.name}</dd>
            </div>
            <div>
              <dt className="inline font-medium">Público: </dt>
              <dd className="inline">
                {state.audienceType === "SELECTED"
                  ? `${state.contactIds.length} contato(s) selecionado(s)`
                  : AUDIENCE_LABEL[state.audienceType]}
              </dd>
            </div>
            <div>
              <dt className="inline font-medium">Canal: </dt>
              <dd className="inline">
                {isEmail
                  ? "E-mail"
                  : activeChannels.find((c) => c.id === state.providerChannelId)?.name}
              </dd>
            </div>
            {isEmail ? (
              <>
                <div>
                  <dt className="inline font-medium">Agente: </dt>
                  <dd className="inline">
                    {agents.find((a) => a.id === state.agentProfileId)?.name}
                  </dd>
                </div>
                <div>
                  <dt className="inline font-medium">Objetivo: </dt>
                  <dd className="inline">{state.objective}</dd>
                </div>
              </>
            ) : (
              <div>
                <dt className="inline font-medium">Template: </dt>
                <dd className="inline">
                  {state.templateId === "__new__"
                    ? state.newTemplateName
                    : templates.find((t) => t.id === state.templateId)?.name}
                </dd>
              </div>
            )}
            <div>
              <dt className="inline font-medium">Execução: </dt>
              <dd className="inline">
                {state.mode === "now"
                  ? "Imediata"
                  : `Agendada para ${new Date(state.scheduledAt).toLocaleString("pt-BR")}`}
              </dd>
            </div>
          </dl>
        )}

        {error && (
          <p className="text-sm text-destructive">
            {isMailMissing(error) && !error.includes("Configurações") ? MAIL_MISSING : error}
          </p>
        )}
      </div>

      <div className="flex justify-between">
        <Button variant="outline" onClick={back} disabled={step === 0 || busy}>
          Voltar
        </Button>
        {step < STEPS.length - 1 ? (
          <Button onClick={next} disabled={busy || (step === 3 && isEmail && !state.previewed)}>
            {busy ? "Salvando..." : "Próximo"}
          </Button>
        ) : (
          <Button onClick={handleFinish} disabled={busy}>
            {busy ? "Processando..." : editing ? "Salvar e iniciar" : "Confirmar e iniciar"}
          </Button>
        )}
      </div>
    </div>
  );
}
