"use client";

import { useMemo, useState } from "react";
import { MailPlus, Trash2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import {
  SEGMENT_DEFAULT_MODULES,
  SEGMENT_OPTIONS,
  type CompanyModuleName,
  type CompanySegment,
  moduleGroupsFor,
} from "@/features/identity/modules/types/modules.types";
import {
  planCoveringModules,
  tenantPlanDefaults,
  tenantPlanModules,
  tenantPlanLabels,
  type TenantFormData,
} from "@/features/identity/tenants/schemas/tenant.schema";
import { maskPhone, onlyDigits } from "@/lib/masks";
import { InvitationLinkPanel } from "@/features/identity/invitations/components/InvitationLinkPanel";
import { useCreateCompanyInvitation, useInvitationWhatsAppAvailable } from "../hooks";
import { CompanyInvitationService } from "../service";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import {
  MailNotConfiguredNotice,
  useCompanyMailStatus,
} from "@/features/masterdata/company/mail/useCompanyMailStatus";
import type {
  CompanyInvitationLink,
  CompanyPrefill,
  DocumentReadResult,
  InvitedCompanyDetails,
} from "../types";
import { CompanyCepInput, withCepAddress } from "./CompanyCepInput";
import { CompanyDocumentButton } from "./CompanyDocumentButton";

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** Módulos antes do plano: o plano é o menor que cobre os módulos marcados. */
const INVITE_STEPS = ["Responsável", "Módulos", "Plano", "Documentos", "Enviar"] as const;
const STEP = { RESPONSIBLE: 0, MODULES: 1, PLAN: 2, DOCUMENTS: 3, SEND: 4 } as const;
const MAX_FILE_BYTES = 10 * 1024 * 1024;
const MAX_FILES = 10;

/** Campos que o admin pode adiantar; o convidado confere e completa ao aceitar. */
const PREFILL_FIELDS: { key: keyof InvitedCompanyDetails; label: string }[] = [
  { key: "legalName", label: "Razão social" },
  { key: "tradingName", label: "Nome fantasia" },
  { key: "cnpj", label: "CNPJ ou CPF" },
  { key: "email", label: "E-mail da empresa" },
  { key: "phone", label: "Telefone" },
  { key: "addressZipCode", label: "CEP" },
  { key: "addressStreet", label: "Rua" },
  { key: "addressNumber", label: "Número" },
  { key: "addressComplement", label: "Complemento" },
  { key: "addressNeighborhood", label: "Bairro" },
  { key: "addressCity", label: "Cidade" },
  { key: "addressState", label: "Estado (UF)" },
];

/** Só os campos preenchidos; `undefined` quando nada foi adiantado. */
function filledPrefill(prefill: CompanyPrefill): CompanyPrefill | undefined {
  const entries = Object.entries(prefill)
    .map(([key, value]) => [key, value?.trim() ?? ""] as const)
    .filter(([, value]) => value);
  return entries.length ? Object.fromEntries(entries) : undefined;
}

/** WhatsApp com DDD: 10 ou 11 dígitos (com ou sem o 55 na frente). */
function validWhatsApp(value: string): boolean {
  const digits = onlyDigits(value);
  return digits.length >= 10 && digits.length <= 13;
}

/**
 * Convite para criar uma empresa (só SUPER_ADMIN). Especialidade, módulos, plano
 * e limite de usuários ficam fixos no convite; o convidado só preenche a conta
 * e os dados da empresa. O plano sai dos módulos marcados (menor plano que cobre).
 */
export function CompanyInvitationDialog() {
  const create = useCreateCompanyInvitation();
  const [open, setOpen] = useState(false);
  const [email, setEmail] = useState("");
  const [name, setName] = useState("");
  const [segment, setSegment] = useState<CompanySegment>("GENERIC");
  const [modules, setModules] = useState<CompanyModuleName[]>([...tenantPlanModules.starter]);
  const plan: TenantFormData["plan"] = useMemo(() => planCoveringModules(modules), [modules]);
  // Plano em que o limite de usuários foi sugerido: trocou o plano, sugere de novo.
  const [usersPlan, setUsersPlan] = useState<TenantFormData["plan"]>("starter");
  const [maxUsers, setMaxUsers] = useState(String(tenantPlanDefaults.starter.maxUsers));
  const [sendEmail, setSendEmail] = useState(true);
  const [sendWhatsApp, setSendWhatsApp] = useState(false);
  const [whatsapp, setWhatsapp] = useState("");
  const [prefill, setPrefill] = useState<CompanyPrefill>({});
  const [prefillOpen, setPrefillOpen] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [created, setCreated] = useState<CompanyInvitationLink | null>(null);
  const [step, setStep] = useState(0);
  const [files, setFiles] = useState<File[]>([]);
  const [uploading, setUploading] = useState(false);
  const sending = create.isPending || uploading;
  const { user } = useAuth();
  // O convite sai do e-mail da empresa de quem convida.
  const mailStatus = useCompanyMailStatus(open ? user?.companyId : null);
  const mailMissing = sendEmail && mailStatus.data === false;
  const whatsAppStatus = useInvitationWhatsAppAvailable(open);
  const whatsAppAvailable = whatsAppStatus.data === true;
  const whatsAppChosen = whatsAppAvailable && sendWhatsApp;

  function reset() {
    setEmail("");
    setName("");
    setSegment("GENERIC");
    setModules([...tenantPlanModules.starter]);
    setUsersPlan("starter");
    setMaxUsers(String(tenantPlanDefaults.starter.maxUsers));
    setSendEmail(true);
    setSendWhatsApp(false);
    setWhatsapp("");
    setPrefill({});
    setPrefillOpen(false);
    setError(null);
    setCreated(null);
    setStep(0);
    setFiles([]);
  }

  /** Confere a etapa atual antes de avançar. */
  function stepError(current: number): string | null {
    if (current === STEP.RESPONSIBLE && !EMAIL_PATTERN.test(email.trim()))
      return "Informe um e-mail válido.";
    if (current === STEP.MODULES && modules.length === 0) return "Selecione ao menos um módulo.";
    if (current === STEP.PLAN) {
      const users = Number(maxUsers);
      if (!Number.isInteger(users) || users < 1) return "Limite de usuários inválido.";
    }
    if (current === STEP.SEND && whatsAppChosen && !validWhatsApp(whatsapp))
      return "Informe o WhatsApp do convidado com DDD.";
    return null;
  }

  /** Ao chegar no plano, o limite de usuários segue o plano calculado (se o plano mudou). */
  function goTo(target: number) {
    if (target === STEP.PLAN && usersPlan !== plan) {
      setUsersPlan(plan);
      setMaxUsers(String(tenantPlanDefaults[plan].maxUsers));
    }
    setStep(target);
  }

  function next() {
    const problem = stepError(step);
    setError(problem);
    if (!problem) goTo(Math.min(step + 1, INVITE_STEPS.length - 1));
  }

  /** Etapas do topo: volta para qualquer etapa já passada. */
  function backTo(target: number) {
    if (target >= step || sending) return;
    setError(null);
    goTo(target);
  }

  function changeSegment(value: CompanySegment) {
    setSegment(value);
    setModules([...SEGMENT_DEFAULT_MODULES[value]]);
  }

  function toggle(module: CompanyModuleName, checked: boolean) {
    setModules((current) =>
      checked
        ? [...current.filter((m) => m !== module), module]
        : current.filter((m) => m !== module),
    );
  }

  /** O documento lido sobrescreve os campos que trouxe; os outros ficam como estão. */
  function applyDocument(result: DocumentReadResult) {
    setPrefill((current) => ({ ...current, ...(filledPrefill(result.company ?? {}) ?? {}) }));
    setPrefillOpen(true);
  }

  function submit() {
    const problem =
      stepError(STEP.RESPONSIBLE) ??
      stepError(STEP.MODULES) ??
      stepError(STEP.PLAN) ??
      stepError(STEP.SEND);
    if (problem) return setError(problem);
    const users = Number(maxUsers);
    setError(null);
    create.mutate(
      {
        email: email.trim(),
        name: name.trim() || undefined,
        segment,
        enabledModules: modules,
        plan,
        maxUsers: users,
        sendEmail,
        company: filledPrefill(prefill),
        whatsappPhone: whatsAppChosen ? onlyDigits(whatsapp) : undefined,
      },
      { onSuccess: (link) => void attachAndFinish(link) },
    );
  }

  /** O convite já existe: anexa os documentos (falha em um não desfaz o convite). */
  async function attachAndFinish(link: CompanyInvitationLink) {
    if (files.length > 0) {
      setUploading(true);
      const failed: string[] = [];
      for (const file of files) {
        try {
          await CompanyInvitationService.uploadDocument(link.invitation.id, file);
        } catch {
          failed.push(file.name);
        }
      }
      setUploading(false);
      if (failed.length > 0) {
        toast.warning(`Convite criado, mas não foi possível anexar: ${failed.join(", ")}`);
      }
    }
    setCreated(link);
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        if (!next) reset();
      }}
    >
      <DialogTrigger asChild>
        <Button variant="outline">
          <MailPlus className="mr-1 h-4 w-4" />
          Convidar empresa
        </Button>
      </DialogTrigger>
      <DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{created ? "Convite criado" : "Convidar para criar empresa"}</DialogTitle>
          <DialogDescription>
            {created
              ? `Envie o link para ${created.invitation.email}.`
              : "O convidado cria a conta, confere os dados da empresa e entra como administrador."}
          </DialogDescription>
        </DialogHeader>

        {created ? (
          <InvitationLinkPanel
            link={created}
            companyName="sua nova empresa"
            onClose={() => setOpen(false)}
          />
        ) : (
          <div className="space-y-5">
            <InviteStepper current={step} onSelect={backTo} />

            {step === STEP.RESPONSIBLE && (
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="space-y-2">
                  <Label htmlFor="company-invite-email">E-mail do convidado</Label>
                  <Input
                    id="company-invite-email"
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="dono@empresa.com"
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="company-invite-name">Nome (opcional)</Label>
                  <Input
                    id="company-invite-name"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                  />
                </div>
              </div>
            )}

            {step === STEP.MODULES && (
              <div className="space-y-4">
                <div className="space-y-2 sm:max-w-xs">
                  <Label htmlFor="company-invite-segment">Especialidade</Label>
                  <Select value={segment} onValueChange={(v) => changeSegment(v as CompanySegment)}>
                    <SelectTrigger id="company-invite-segment">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {SEGMENT_OPTIONS.map((option) => (
                        <SelectItem key={option.value} value={option.value}>
                          {option.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <p className="text-xs text-muted-foreground">
                    Não muda depois: outra especialidade exige outra empresa.
                  </p>
                </div>
                <fieldset className="space-y-3">
                  <legend className="text-sm font-medium">Módulos habilitados</legend>
                  <p className="text-xs text-muted-foreground">
                    O plano é escolhido pelos módulos marcados: plano atual{" "}
                    <span className="font-medium text-foreground">{tenantPlanLabels[plan]}</span>.
                  </p>
                  {moduleGroupsFor(segment).map((group) => (
                    <div key={group.title} className="space-y-2">
                      <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                        {group.title}
                      </p>
                      <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                        {group.options.map(({ value: module, label }) => (
                          <div key={module} className="flex items-center gap-2">
                            <Checkbox
                              id={`company-invite-module-${module}`}
                              checked={modules.includes(module)}
                              onCheckedChange={(checked) => toggle(module, checked === true)}
                            />
                            <Label htmlFor={`company-invite-module-${module}`}>{label}</Label>
                          </div>
                        ))}
                      </div>
                    </div>
                  ))}
                </fieldset>
              </div>
            )}

            {step === STEP.PLAN && (
              <div className="space-y-3">
                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="space-y-1 rounded-md border border-border p-3">
                    <p className="text-xs text-muted-foreground">Plano (pelos módulos)</p>
                    <p className="font-semibold" data-testid="company-invite-plan">
                      {tenantPlanLabels[plan]}
                    </p>
                    <p className="text-xs text-muted-foreground">
                      {tenantPlanDefaults[plan].price} · {modules.length} módulos
                    </p>
                  </div>
                  <div className="space-y-2">
                    <Label htmlFor="company-invite-max-users">Usuários</Label>
                    <Input
                      id="company-invite-max-users"
                      type="number"
                      min={1}
                      value={maxUsers}
                      onChange={(e) => setMaxUsers(e.target.value)}
                    />
                    <p className="text-xs text-muted-foreground">
                      Padrão do plano: {tenantPlanDefaults[plan].maxUsers}.
                    </p>
                  </div>
                </div>
                <p className="text-xs text-muted-foreground">
                  Para mudar o plano, volte em Módulos e marque ou desmarque módulos.
                </p>
              </div>
            )}

            {step === STEP.DOCUMENTS && (
              <div className="space-y-4">
                <CompanyDocumentButton onRead={applyDocument} />

                <details
                  className="rounded-md border border-border p-3"
                  open={prefillOpen}
                  onToggle={(e) => setPrefillOpen(e.currentTarget.open)}
                >
                  <summary className="cursor-pointer text-sm font-medium">
                    Adiantar dados da empresa (opcional)
                  </summary>
                  <p className="mt-2 text-xs text-muted-foreground">
                    O convidado recebe estes campos já preenchidos e só confere. O documento pode
                    ser CNPJ ou CPF, e também pode ficar em branco.
                  </p>
                  <div className="mt-3 grid gap-3 sm:grid-cols-2">
                    {PREFILL_FIELDS.map((field) => (
                      <div key={field.key} className="space-y-1">
                        <Label htmlFor={`company-invite-prefill-${field.key}`}>{field.label}</Label>
                        {field.key === "addressZipCode" ? (
                          <CompanyCepInput
                            id={`company-invite-prefill-${field.key}`}
                            value={prefill.addressZipCode ?? ""}
                            onChange={(zip) =>
                              setPrefill((current) => ({ ...current, addressZipCode: zip }))
                            }
                            onAddress={(address) =>
                              setPrefill((current) => withCepAddress(current, address))
                            }
                          />
                        ) : (
                          <Input
                            id={`company-invite-prefill-${field.key}`}
                            value={prefill[field.key] ?? ""}
                            onChange={(e) =>
                              setPrefill((current) => ({ ...current, [field.key]: e.target.value }))
                            }
                          />
                        )}
                      </div>
                    ))}
                  </div>
                </details>

                <InviteAttachments files={files} onChange={setFiles} />
              </div>
            )}

            {step === STEP.SEND && (
              <div className="space-y-4">
                <InviteSummary
                  email={email}
                  segment={segment}
                  plan={plan}
                  maxUsers={maxUsers}
                  modules={modules.length}
                  files={files.length}
                />
                <div className="flex items-center gap-2">
                  <Checkbox
                    id="company-invite-send-email"
                    checked={sendEmail}
                    onCheckedChange={(checked) => setSendEmail(checked === true)}
                  />
                  <Label htmlFor="company-invite-send-email">Enviar convite por e-mail</Label>
                </div>

                {mailMissing && <MailNotConfiguredNotice />}

                {whatsAppAvailable ? (
                  <div className="space-y-2 rounded-md border border-border p-3">
                    <div className="flex items-center gap-2">
                      <Checkbox
                        id="company-invite-send-whatsapp"
                        checked={sendWhatsApp}
                        onCheckedChange={(checked) => setSendWhatsApp(checked === true)}
                      />
                      <Label htmlFor="company-invite-send-whatsapp">
                        Enviar convite pelo WhatsApp da empresa
                      </Label>
                    </div>
                    {sendWhatsApp && (
                      <div className="space-y-1 sm:max-w-xs">
                        <Label htmlFor="company-invite-whatsapp">WhatsApp do convidado</Label>
                        <Input
                          id="company-invite-whatsapp"
                          inputMode="tel"
                          placeholder="(00) 00000-0000"
                          value={whatsapp}
                          onChange={(e) => setWhatsapp(maskPhone(e.target.value))}
                        />
                        <p className="text-xs text-muted-foreground">
                          O link sai pelo número conectado e a conversa fica no Atendimento.
                        </p>
                      </div>
                    )}
                  </div>
                ) : (
                  whatsAppStatus.isSuccess && (
                    <p className="text-xs text-muted-foreground">
                      Para enviar pelo WhatsApp, conecte o WhatsApp da empresa em Conexões.
                    </p>
                  )
                )}
              </div>
            )}

            {error && (
              <p role="alert" className="text-sm text-destructive">
                {error}
              </p>
            )}

            <div className="flex justify-end gap-2">
              {step === STEP.RESPONSIBLE ? (
                <Button type="button" variant="ghost" onClick={() => setOpen(false)}>
                  Cancelar
                </Button>
              ) : (
                <Button
                  type="button"
                  variant="outline"
                  onClick={() => backTo(step - 1)}
                  disabled={sending}
                >
                  Voltar
                </Button>
              )}
              {step < INVITE_STEPS.length - 1 ? (
                <Button type="button" onClick={next}>
                  Continuar
                </Button>
              ) : (
                <Button type="button" onClick={submit} disabled={sending || mailMissing}>
                  {sending ? "Enviando..." : "Enviar convite"}
                </Button>
              )}
            </div>
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}

/** Etapas já passadas viram botões para voltar direto a elas. */
function InviteStepper({
  current,
  onSelect,
}: {
  current: number;
  onSelect: (index: number) => void;
}) {
  return (
    <ol className="flex flex-wrap gap-x-4 gap-y-1 text-xs" aria-label="Etapas do convite">
      {INVITE_STEPS.map((label, index) => (
        <li
          key={label}
          aria-current={index === current ? "step" : undefined}
          className={index === current ? "font-semibold text-primary" : "text-muted-foreground"}
        >
          {index < current ? (
            <button
              type="button"
              className="underline-offset-2 hover:text-primary hover:underline"
              onClick={() => onSelect(index)}
            >
              {index + 1}. {label}
            </button>
          ) : (
            <>
              {index + 1}. {label}
            </>
          )}
        </li>
      ))}
    </ol>
  );
}

/** Documentos que o cliente já mandou: vão com o convite e o convidado confere no aceite. */
function InviteAttachments({
  files,
  onChange,
}: {
  files: File[];
  onChange: (files: File[]) => void;
}) {
  const [problem, setProblem] = useState<string | null>(null);

  function add(list: FileList | null) {
    if (!list) return;
    const picked = Array.from(list);
    const tooBig = picked.find((file) => file.size > MAX_FILE_BYTES);
    if (tooBig) return setProblem(`${tooBig.name} passa de 10 MB.`);
    const next = [...files, ...picked].slice(0, MAX_FILES);
    setProblem(files.length + picked.length > MAX_FILES ? `Até ${MAX_FILES} documentos.` : null);
    onChange(next);
  }

  return (
    <div className="space-y-2 rounded-md border border-border p-3">
      <Label htmlFor="company-invite-files" className="text-sm font-medium">
        Anexar documentos da empresa (opcional)
      </Label>
      <p className="text-xs text-muted-foreground">
        PDF, JPG ou PNG até 10 MB. O convidado vê estes arquivos ao aceitar e eles vão para os
        arquivos da empresa criada.
      </p>
      <Input
        id="company-invite-files"
        type="file"
        multiple
        accept="application/pdf,image/jpeg,image/png"
        onChange={(e) => {
          add(e.target.files);
          e.target.value = "";
        }}
      />
      {problem && <p className="text-xs text-destructive">{problem}</p>}
      {files.length > 0 && (
        <ul className="space-y-1">
          {files.map((file, index) => (
            <li
              key={`${file.name}-${index}`}
              className="flex items-center justify-between gap-2 text-sm"
            >
              <span className="truncate">{file.name}</span>
              <Button
                type="button"
                variant="ghost"
                size="sm"
                aria-label={`Remover ${file.name}`}
                onClick={() => onChange(files.filter((_, i) => i !== index))}
              >
                <Trash2 className="h-4 w-4" />
              </Button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

function InviteSummary({
  email,
  segment,
  plan,
  maxUsers,
  modules,
  files,
}: {
  email: string;
  segment: CompanySegment;
  plan: TenantFormData["plan"];
  maxUsers: string;
  modules: number;
  files: number;
}) {
  const segmentLabel = SEGMENT_OPTIONS.find((o) => o.value === segment)?.label ?? segment;
  return (
    <dl className="grid grid-cols-2 gap-3 rounded-md border border-border p-3 text-sm">
      <div className="col-span-2">
        <dt className="text-xs text-muted-foreground">Convidado</dt>
        <dd className="break-all font-medium">{email.trim()}</dd>
      </div>
      <div>
        <dt className="text-xs text-muted-foreground">Especialidade</dt>
        <dd className="font-medium">{segmentLabel}</dd>
      </div>
      <div>
        <dt className="text-xs text-muted-foreground">Plano</dt>
        <dd className="font-medium">
          {tenantPlanLabels[plan]} · até {maxUsers} usuários
        </dd>
      </div>
      <div>
        <dt className="text-xs text-muted-foreground">Módulos</dt>
        <dd className="font-medium">{modules}</dd>
      </div>
      <div>
        <dt className="text-xs text-muted-foreground">Documentos</dt>
        <dd className="font-medium">{files}</dd>
      </div>
      <p className="col-span-2 text-xs text-muted-foreground">
        O convidado não pode mudar especialidade, plano, usuários nem módulos. Seu e-mail aparece
        para ele como contato de suporte.
      </p>
    </dl>
  );
}
