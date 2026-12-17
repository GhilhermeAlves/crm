"use client";

import { useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { isAxiosError } from "axios";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import {
  useCreateCampaign,
  useAttachChannel,
  useTemplates,
  useUpdateCampaign,
} from "@/features/automation/campaigns/hooks/useCampaigns";
import { useChannels } from "@/features/communication/omnichannel/hooks/useOmnichannel";
import { PageTitle } from "@/components/common/PageTitle";
import { ContactPicker } from "./ContactPicker";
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
  providerChannelId: string;
  templateId: string;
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
  providerChannelId: "",
  templateId: "",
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
    providerChannelId: campaign.providerChannelId ?? "",
    templateId: campaign.templateId ?? "",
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

  const activeChannels = useMemo(
    () => (channelsData || []).filter((c) => c.status === "ACTIVE"),
    [channelsData],
  );
  const templates = templatesData?.content ?? [];

  const update = (partial: Partial<WizardState>) => setState((s) => ({ ...s, ...partial }));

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
        if (!state.providerChannelId) return "Selecione um canal ativo.";
        return null;
      case 3:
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

  const handleFinish = async () => {
    setError(null);
    try {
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

      let templateId = state.templateId;
      if (templateId === "__new__") {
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

      await attachChannelMutation.mutateAsync({
        id: campaign.id,
        data: {
          channelType: "WHATSAPP",
          providerChannelId: state.providerChannelId,
          templateId,
        },
      });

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
    createMutation.isPending || updateMutation.isPending || attachChannelMutation.isPending;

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

        {step === 3 && (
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
                {activeChannels.find((c) => c.id === state.providerChannelId)?.name}
              </dd>
            </div>
            <div>
              <dt className="inline font-medium">Template: </dt>
              <dd className="inline">
                {state.templateId === "__new__"
                  ? state.newTemplateName
                  : templates.find((t) => t.id === state.templateId)?.name}
              </dd>
            </div>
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

        {error && <p className="text-sm text-destructive">{error}</p>}
      </div>

      <div className="flex justify-between">
        <Button variant="outline" onClick={back} disabled={step === 0 || busy}>
          Voltar
        </Button>
        {step < STEPS.length - 1 ? (
          <Button onClick={next} disabled={busy}>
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
