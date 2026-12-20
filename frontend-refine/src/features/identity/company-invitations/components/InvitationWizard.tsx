"use client";

import { useRef, useState, type Dispatch, type SetStateAction } from "react";
import { useRouter } from "next/navigation";
import { useQueryClient } from "@tanstack/react-query";
import { Check, Download, FileText, Loader2, Lock, Mail } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { PasswordRequirements } from "@/features/identity/auth/components/PasswordRequirements";
import { PASSWORD_PATTERN } from "@/features/identity/auth/schemas/auth.schema";
import { useForgotPassword, useMe } from "@/features/identity/auth/hooks/useAuthMutations";
import {
  MODULE_OPTIONS,
  moduleGroupsFor,
  type CompanyModuleName,
} from "@/features/identity/modules/types/modules.types";
import { tenantPlanLabels } from "@/features/identity/tenants/schemas/tenant.schema";
import { loginWithGateway, logoutWithGateway } from "@/lib/gateway-auth";
import { ROUTES, companyInvitationPath } from "@/lib/constants";
import { cn } from "@/lib/utils";
import { MODULE_PITCH, modulePriceLabel } from "../modulePitch";
import { CompanyInvitationService } from "../service";
import type { CompanyInvitationPreview, InvitationDocument, InvitedCompanyDetails } from "../types";
import { CompanyCepInput, withCepAddress } from "./CompanyCepInput";
import { Centered } from "./CompanyInvitationLanding";
import {
  ADDRESS_FIELDS,
  REGISTRATION_FIELDS,
  SEGMENT_LABEL,
  errorMessage,
  formatBytes,
  initialCompany,
  missingField,
  type CompanyField,
} from "./invitationForm";

const STEPS = ["Acesso", "Cadastro", "Módulos", "Plano", "Endereço", "Concluir"] as const;

const MODULE_LABEL = new Map<string, string>(MODULE_OPTIONS.map((o) => [o.value, o.label]));

/**
 * Etapas do convite (decisões de 2026-12-19): acesso (senha nova ou, para conta existente, entrar e
 * trocar a senha), cadastro com os documentos adiantados, plano só leitura, módulos habilitados e
 * vitrine dos demais (pedido por e-mail a quem convidou), endereço e conclusão.
 */
export function InvitationWizard({
  token,
  preview,
  onDone,
}: {
  token: string;
  preview: CompanyInvitationPreview;
  onDone: () => void;
}) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [step, setStep] = useState(0);
  const [name, setName] = useState(preview.inviteeName ?? "");
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [company, setCompany] = useState<InvitedCompanyDetails>(() => initialCompany(preview));
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  // Trava síncrona: dois cliques antes do re-render não geram dois POSTs.
  const inFlight = useRef(false);

  function validate(current: number): string | null {
    if (current === 0 && !preview.hasAccount) {
      if (name.trim().length < 3) return "Nome deve ter no mínimo 3 caracteres.";
      if (!PASSWORD_PATTERN.test(password)) return "Sua senha ainda não atende aos requisitos.";
      if (password !== confirm) return "Senhas não conferem.";
    }
    if (current === 1) return missingField(company, REGISTRATION_FIELDS);
    if (current === 4) return missingField(company, ADDRESS_FIELDS);
    return null;
  }

  function next() {
    const problem = validate(step);
    setError(problem);
    if (!problem) setStep((s) => Math.min(s + 1, STEPS.length - 1));
  }

  function back() {
    setError(null);
    setStep((s) => Math.max(s - 1, 0));
  }

  /** Etapas do topo: volta para uma etapa já passada. A de acesso só volta para conta nova. */
  function backTo(target: number) {
    if (target >= step || submitting) return;
    if (target === 0 && preview.hasAccount) return;
    setError(null);
    setStep(target);
  }

  async function finish() {
    if (inFlight.current) return;
    const problem = validate(1) ?? validate(4);
    if (problem) return setError(problem);
    setError(null);
    inFlight.current = true;
    setSubmitting(true);
    try {
      if (preview.hasAccount) {
        await CompanyInvitationService.accept(token, company);
        await Promise.all([
          queryClient.invalidateQueries({ queryKey: ["me"] }),
          queryClient.invalidateQueries({ queryKey: ["me", "companies"] }),
        ]);
        router.push(ROUTES.DASHBOARD);
      } else {
        await CompanyInvitationService.register({ token, name: name.trim(), password, company });
        onDone();
        loginWithGateway(ROUTES.DASHBOARD);
      }
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      inFlight.current = false;
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-5">
      <Stepper current={step} onSelect={backTo} lockFirst={preview.hasAccount} />

      {step === 0 &&
        (preview.hasAccount ? (
          <ExistingAccountAccess token={token} preview={preview} onReady={next} />
        ) : (
          <NewAccountAccess
            name={name}
            password={password}
            confirm={confirm}
            onName={setName}
            onPassword={setPassword}
            onConfirm={setConfirm}
          />
        ))}
      {step === 1 && (
        <div className="space-y-5">
          <FieldsBlock
            legend="Dados da empresa"
            hint="Confira os dados e complete o que faltar."
            fields={REGISTRATION_FIELDS}
            value={company}
            onChange={setCompany}
          />
          <DocumentsBlock token={token} documents={preview.documents} />
        </div>
      )}
      {step === 2 && <ModulesBlock token={token} preview={preview} />}
      {step === 3 && <PlanBlock preview={preview} />}
      {step === 4 && (
        <FieldsBlock
          legend="Endereço da empresa"
          hint="Digite o CEP para buscar o endereço e confira o número e o complemento."
          fields={ADDRESS_FIELDS}
          value={company}
          onChange={setCompany}
        />
      )}
      {step === 5 && <FinishBlock preview={preview} company={company} />}

      {error && (
        <p role="alert" className="text-sm text-crm-danger">
          {error}
        </p>
      )}

      {/* Conta existente avança pela própria etapa de acesso (depois da senha nova). */}
      {!(step === 0 && preview.hasAccount) && (
        <div className="flex gap-2">
          {step > 0 && (
            <Button variant="outline" className="flex-1" onClick={back} disabled={submitting}>
              Voltar
            </Button>
          )}
          {step < STEPS.length - 1 ? (
            <Button className="flex-1" onClick={next}>
              Continuar
            </Button>
          ) : (
            <Button className="flex-1" onClick={finish} disabled={submitting}>
              {submitting && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
              {submitting
                ? "Criando..."
                : preview.hasAccount
                  ? "Criar empresa"
                  : "Criar conta e empresa"}
            </Button>
          )}
        </div>
      )}
    </div>
  );
}

function Stepper({
  current,
  onSelect,
  lockFirst,
}: {
  current: number;
  onSelect: (index: number) => void;
  /** Conta existente: a senha já foi trocada, não volta para o acesso. */
  lockFirst: boolean;
}) {
  return (
    <ol className="flex flex-wrap justify-center gap-x-3 gap-y-1 text-xs" aria-label="Etapas">
      {STEPS.map((label, index) => (
        <li
          key={label}
          aria-current={index === current ? "step" : undefined}
          className={cn(
            "flex items-center gap-1",
            index === current ? "font-semibold text-crm-primary" : "text-crm-text-secondary",
          )}
        >
          {index < current && !(index === 0 && lockFirst) ? (
            <button
              type="button"
              className="flex items-center gap-1 underline-offset-2 hover:text-crm-primary hover:underline"
              onClick={() => onSelect(index)}
            >
              <Check className="h-3 w-3" />
              {label}
            </button>
          ) : (
            <>
              {index < current ? <Check className="h-3 w-3" /> : <span>{index + 1}.</span>}
              {label}
            </>
          )}
        </li>
      ))}
    </ol>
  );
}

function NewAccountAccess({
  name,
  password,
  confirm,
  onName,
  onPassword,
  onConfirm,
}: {
  name: string;
  password: string;
  confirm: string;
  onName: (v: string) => void;
  onPassword: (v: string) => void;
  onConfirm: (v: string) => void;
}) {
  return (
    <fieldset className="space-y-3">
      <legend className="text-sm font-medium text-crm-text">Sua conta</legend>
      <p className="text-xs text-crm-text-secondary">
        Primeiro acesso: crie a senha que você vai usar para entrar no CRM.
      </p>
      <div className="space-y-1">
        <Label htmlFor="signup-name">Seu nome</Label>
        <Input id="signup-name" value={name} onChange={(e) => onName(e.target.value)} />
      </div>
      <PasswordPair
        idPrefix="signup"
        password={password}
        confirm={confirm}
        onPassword={onPassword}
        onConfirm={onConfirm}
      />
    </fieldset>
  );
}

function PasswordPair({
  idPrefix,
  password,
  confirm,
  onPassword,
  onConfirm,
}: {
  idPrefix: string;
  password: string;
  confirm: string;
  onPassword: (v: string) => void;
  onConfirm: (v: string) => void;
}) {
  return (
    <>
      <div className="grid gap-3 sm:grid-cols-2">
        <div className="space-y-1">
          <Label htmlFor={`${idPrefix}-password`}>Senha</Label>
          <Input
            id={`${idPrefix}-password`}
            type="password"
            autoComplete="new-password"
            value={password}
            onChange={(e) => onPassword(e.target.value)}
          />
        </div>
        <div className="space-y-1">
          <Label htmlFor={`${idPrefix}-confirm`}>Confirmar senha</Label>
          <Input
            id={`${idPrefix}-confirm`}
            type="password"
            autoComplete="new-password"
            value={confirm}
            onChange={(e) => onConfirm(e.target.value)}
          />
        </div>
      </div>
      <PasswordRequirements value={password} />
    </>
  );
}

/** Quem esqueceu a senha recebe o link de redefinição no próprio e-mail. */
function ForgotPasswordByEmail({ email }: { email: string }) {
  const forgot = useForgotPassword();
  const [sent, setSent] = useState(false);

  if (sent) {
    return (
      <p className="text-sm text-crm-text-secondary" role="status">
        Enviamos para <span className="break-all font-medium text-crm-text">{email}</span> um link
        para criar uma nova senha. Depois volte a este convite e clique em Entrar.
      </p>
    );
  }

  return (
    <Button
      variant="link"
      className="h-auto p-0 text-sm"
      disabled={forgot.isPending}
      onClick={() => forgot.mutate({ email }, { onSettled: () => setSent(true) })}
    >
      {forgot.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
      Esqueci minha senha
    </Button>
  );
}

/**
 * Conta que já existe: entra com a senha que tem (ou redefine pelo e-mail) e, logo depois do
 * login, define obrigatoriamente uma senha nova. O servidor só aceita o convite depois disso.
 */
function ExistingAccountAccess({
  token,
  preview,
  onReady,
}: {
  token: string;
  preview: CompanyInvitationPreview;
  onReady: () => void;
}) {
  const queryClient = useQueryClient();
  const me = useMe(true);
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  if (me.isLoading) {
    return (
      <Centered
        icon={<Loader2 className="h-5 w-5 animate-spin" />}
        text="Verificando sua sessão..."
      />
    );
  }

  const user = me.data ?? null;
  if (!user) {
    return (
      <div className="space-y-4 text-center">
        <p className="text-sm text-crm-text-secondary">
          Este e-mail já tem conta. Entre com ela para criar a empresa.
        </p>
        <Button className="w-full" onClick={() => loginWithGateway(companyInvitationPath(token))}>
          Entrar
        </Button>
        <ForgotPasswordByEmail email={preview.email} />
      </div>
    );
  }

  if (user.email?.toLowerCase() !== preview.email.toLowerCase()) {
    return (
      <div className="space-y-4 text-center">
        <p className="text-sm text-crm-text-secondary">
          Você está conectado como <span className="font-medium text-crm-text">{user.email}</span>,
          mas este convite é para <span className="font-medium text-crm-text">{preview.email}</span>
          . Saia e abra o link novamente com a conta correta.
        </p>
        <Button variant="outline" className="w-full" onClick={() => logoutWithGateway()}>
          Sair
        </Button>
      </div>
    );
  }

  if (preview.passwordUpdated) {
    return (
      <div className="space-y-4 text-center">
        <p className="text-sm text-crm-text-secondary">
          Senha atualizada. Agora confira os dados da sua empresa.
        </p>
        <Button className="w-full" onClick={onReady}>
          Continuar
        </Button>
      </div>
    );
  }

  async function save() {
    if (saving) return;
    if (!PASSWORD_PATTERN.test(password))
      return setError("Sua senha ainda não atende aos requisitos.");
    if (password !== confirm) return setError("Senhas não conferem.");
    setError(null);
    setSaving(true);
    try {
      await CompanyInvitationService.updatePassword(token, password);
      await queryClient.invalidateQueries({ queryKey: ["company-invitation-preview", token] });
      onReady();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  return (
    <fieldset className="space-y-3">
      <legend className="text-sm font-medium text-crm-text">Defina uma nova senha</legend>
      <p className="text-xs text-crm-text-secondary">
        Por segurança, quem já tinha conta cria uma senha nova antes de abrir a empresa.
      </p>
      <PasswordPair
        idPrefix="new"
        password={password}
        confirm={confirm}
        onPassword={setPassword}
        onConfirm={setConfirm}
      />
      {error && (
        <p role="alert" className="text-sm text-crm-danger">
          {error}
        </p>
      )}
      <Button className="w-full" onClick={save} disabled={saving}>
        {saving && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
        Salvar nova senha
      </Button>
    </fieldset>
  );
}

function FieldsBlock({
  legend,
  hint,
  fields,
  value,
  onChange,
}: {
  legend: string;
  hint: string;
  fields: CompanyField[];
  value: InvitedCompanyDetails;
  onChange: Dispatch<SetStateAction<InvitedCompanyDetails>>;
}) {
  return (
    <fieldset className="space-y-3">
      <legend className="text-sm font-medium text-crm-text">{legend}</legend>
      <p className="text-xs text-crm-text-secondary">{hint}</p>
      <div className="grid gap-3 sm:grid-cols-2">
        {fields.map((field) => (
          <div key={field.key} className="space-y-1">
            <Label htmlFor={`company-${field.key}`}>
              {field.label}
              {field.optional ? " (opcional)" : ""}
            </Label>
            {field.key === "addressZipCode" ? (
              <CompanyCepInput
                id={`company-${field.key}`}
                value={value.addressZipCode ?? ""}
                onChange={(zip) => onChange((current) => ({ ...current, addressZipCode: zip }))}
                onAddress={(address) => onChange((current) => withCepAddress(current, address))}
              />
            ) : (
              <Input
                id={`company-${field.key}`}
                value={value[field.key] ?? ""}
                onChange={(e) =>
                  onChange((current) => ({ ...current, [field.key]: e.target.value }))
                }
              />
            )}
          </div>
        ))}
      </div>
    </fieldset>
  );
}

function DocumentsBlock({ token, documents }: { token: string; documents: InvitationDocument[] }) {
  const [downloading, setDownloading] = useState<string | null>(null);
  if (documents.length === 0) return null;

  async function download(doc: InvitationDocument) {
    setDownloading(doc.id);
    try {
      const blob = await CompanyInvitationService.downloadDocument(token, doc.id);
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = doc.fileName;
      link.click();
      URL.revokeObjectURL(url);
    } finally {
      setDownloading(null);
    }
  }

  return (
    <section className="space-y-2" aria-label="Documentos do convite">
      <p className="text-sm font-medium text-crm-text">Documentos já enviados</p>
      <p className="text-xs text-crm-text-secondary">
        Quem enviou o convite já anexou estes documentos. Eles vão para os arquivos da sua empresa.
      </p>
      <ul className="space-y-1">
        {documents.map((doc) => (
          <li
            key={doc.id}
            className="flex items-center justify-between gap-2 rounded-md border px-3 py-2 text-sm"
          >
            <span className="flex min-w-0 items-center gap-2">
              <FileText className="h-4 w-4 shrink-0 text-crm-text-secondary" />
              <span className="truncate">{doc.fileName}</span>
              <span className="shrink-0 text-xs text-crm-text-secondary">
                {formatBytes(doc.sizeBytes)}
              </span>
            </span>
            <Button
              variant="ghost"
              size="sm"
              aria-label={`Baixar ${doc.fileName}`}
              disabled={downloading === doc.id}
              onClick={() => download(doc)}
            >
              {downloading === doc.id ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <Download className="h-4 w-4" />
              )}
            </Button>
          </li>
        ))}
      </ul>
    </section>
  );
}

function SupportContact({ email, text }: { email: string | null; text: string }) {
  return (
    <div className="flex items-start gap-2 rounded-md bg-crm-surface-bg p-3 text-sm">
      <Mail className="mt-0.5 h-4 w-4 shrink-0 text-crm-primary" />
      <p className="text-crm-text-secondary">
        {text}{" "}
        {email ? (
          <a className="break-all font-medium text-crm-primary underline" href={`mailto:${email}`}>
            {email}
          </a>
        ) : (
          <span className="font-medium text-crm-text">quem enviou o convite</span>
        )}
        .
      </p>
    </div>
  );
}

/** Plano só para leitura: nenhuma tela de troca de plano é aberta para o convidado. */
function PlanBlock({ preview }: { preview: CompanyInvitationPreview }) {
  const plan = preview.plan.toLowerCase();
  const price =
    preview.planMonthlyPriceCents == null
      ? null
      : (preview.planMonthlyPriceCents / 100).toLocaleString("pt-BR", {
          style: "currency",
          currency: "BRL",
        });
  return (
    <section className="space-y-3" aria-label="Seu plano">
      <p className="text-sm font-medium text-crm-text">Seu plano</p>
      <dl className="grid grid-cols-2 gap-3 rounded-md border p-3 text-sm">
        <div>
          <dt className="text-xs text-crm-text-secondary">Plano</dt>
          <dd className="font-semibold">{tenantPlanLabels[plan] ?? preview.plan}</dd>
        </div>
        <div>
          <dt className="text-xs text-crm-text-secondary">Valor</dt>
          <dd className="font-semibold">{price ? `${price}/mês` : "Conforme combinado"}</dd>
        </div>
        <div>
          <dt className="text-xs text-crm-text-secondary">Especialidade</dt>
          <dd className="font-semibold">{SEGMENT_LABEL.get(preview.segment) ?? preview.segment}</dd>
        </div>
        <div>
          <dt className="text-xs text-crm-text-secondary">Usuários</dt>
          <dd className="font-semibold">até {preview.maxUsers}</dd>
        </div>
      </dl>
      <SupportContact
        email={preview.supportEmail}
        text="O plano foi definido por quem enviou o convite. Para mudar de plano ou de limite de usuários, fale com o suporte:"
      />
    </section>
  );
}

function ModulesBlock({ token, preview }: { token: string; preview: CompanyInvitationPreview }) {
  const enabled = new Set(preview.enabledModules);
  const all = moduleGroupsFor(preview.segment).flatMap((group) => group.options);
  const active = all.filter((option) => enabled.has(option.value));
  const showcase = all.filter((option) => !enabled.has(option.value));
  const [requested, setRequested] = useState<Record<string, "sending" | "sent" | "failed">>({});

  async function request(module: CompanyModuleName) {
    setRequested((r) => ({ ...r, [module]: "sending" }));
    try {
      const result = await CompanyInvitationService.requestModule(token, module);
      setRequested((r) => ({ ...r, [module]: result.sent ? "sent" : "failed" }));
    } catch {
      setRequested((r) => ({ ...r, [module]: "failed" }));
    }
  }

  return (
    <div className="space-y-5">
      <section className="space-y-2" aria-label="Módulos incluídos">
        <p className="text-sm font-medium text-crm-text">Módulos incluídos no seu plano</p>
        <ul className="grid gap-2 sm:grid-cols-2">
          {active.map((option) => (
            <li key={option.value} className="flex items-start gap-2 text-sm">
              <Check className="mt-0.5 h-4 w-4 shrink-0 text-crm-success" />
              <span>
                <span className="font-medium">{option.label}</span>
                <span className="block text-xs text-crm-text-secondary">{option.description}</span>
              </span>
            </li>
          ))}
        </ul>
      </section>

      {showcase.length > 0 && (
        <section className="space-y-2" aria-label="Outros módulos">
          <p className="text-sm font-medium text-crm-text">Conheça outros módulos</p>
          <p className="text-xs text-crm-text-secondary">
            Eles não fazem parte do seu plano. Clique em Solicitar para pedir a inclusão a quem
            enviou o convite; nada é ativado sem a aprovação.
          </p>
          <ul className="space-y-2">
            {showcase.map((option) => {
              const state = requested[option.value];
              return (
                <li key={option.value} className="space-y-2 rounded-md border p-3 text-sm">
                  <div className="flex items-start justify-between gap-2">
                    <span className="flex items-center gap-2 font-medium">
                      <Lock className="h-3.5 w-3.5 text-crm-text-secondary" />
                      {MODULE_LABEL.get(option.value) ?? option.label}
                    </span>
                    <span className="shrink-0 text-xs font-semibold text-crm-primary">
                      {modulePriceLabel(preview.modulePrices, option.value)}
                    </span>
                  </div>
                  <p className="text-xs text-crm-text-secondary">
                    {MODULE_PITCH[option.value] ?? option.description}
                  </p>
                  {state === "sent" ? (
                    <p className="text-xs font-medium text-crm-success" role="status">
                      Pedido enviado para {preview.supportEmail}.
                    </p>
                  ) : state === "failed" ? (
                    <p className="text-xs text-crm-danger" role="status">
                      Não conseguimos enviar o pedido. Escreva para{" "}
                      {preview.supportEmail ?? "quem enviou o convite"}.
                    </p>
                  ) : (
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={state === "sending"}
                      onClick={() => request(option.value)}
                    >
                      {state === "sending" && <Loader2 className="mr-2 h-3 w-3 animate-spin" />}
                      Solicitar {MODULE_LABEL.get(option.value) ?? option.label}
                    </Button>
                  )}
                </li>
              );
            })}
          </ul>
        </section>
      )}

      <SupportContact
        email={preview.supportEmail}
        text="Dúvidas sobre os módulos? Fale com o suporte:"
      />
    </div>
  );
}

function FinishBlock({
  preview,
  company,
}: {
  preview: CompanyInvitationPreview;
  company: InvitedCompanyDetails;
}) {
  const address = [
    company.addressStreet,
    company.addressNumber,
    company.addressComplement,
    company.addressNeighborhood,
    `${company.addressCity}/${company.addressState}`,
  ]
    .filter((part) => part && part.trim())
    .join(", ");
  return (
    <section className="space-y-3 text-sm" aria-label="Resumo">
      <p className="font-medium text-crm-text">Tudo pronto para criar sua empresa</p>
      <dl className="space-y-2 rounded-md border p-3">
        <div>
          <dt className="text-xs text-crm-text-secondary">Empresa</dt>
          <dd className="font-medium">{company.tradingName}</dd>
        </div>
        <div>
          <dt className="text-xs text-crm-text-secondary">Endereço</dt>
          <dd>{address}</dd>
        </div>
        <div>
          <dt className="text-xs text-crm-text-secondary">Plano</dt>
          <dd>
            {tenantPlanLabels[preview.plan.toLowerCase()] ?? preview.plan} · até {preview.maxUsers}{" "}
            usuários · {preview.enabledModules.length} módulos
          </dd>
        </div>
      </dl>
      <p className="text-xs text-crm-text-secondary">
        Ao concluir, você entra no CRM com um tour rápido para começar.
      </p>
    </section>
  );
}
