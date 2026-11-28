"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { ClipboardCheck, Loader2, Microscope } from "lucide-react";
import api from "@/lib/api";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useCompanyId } from "@/features/identity/auth/hooks/useCompanyId";
import { useCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";

type Suggestion = "ASSESSMENT" | "REASSESSMENT" | "SESSION";

type VisitView = {
  appointmentId: string;
  contactId: string | null;
  status: string;
  suggestion: Suggestion;
  assessmentId: string | null;
  previousAssessmentId: string | null;
  procedures: { id: string; name: string }[];
};

type SessionResult = { completed: string[]; created: string[]; appointmentCompleted: boolean };

const visitBase = (companyId: string, appointmentId: string) =>
  `/companies/${companyId}/appointments/${appointmentId}/visit`;

function errorMessage(error: unknown, fallback: string) {
  return (
    (error as { response?: { data?: { message?: string } } })?.response?.data?.message ?? fallback
  );
}

/** O que a consulta vira: avaliação/reavaliação tricológica ou sessão de procedimentos. */
export function VisitActions({ appointmentId }: { appointmentId: string }) {
  const companyId = useCompanyId();
  const router = useRouter();
  const queryClient = useQueryClient();
  const { can } = useAuthorization();
  const { data: modules } = useCompanyModules(companyId);
  const trichology = Boolean(modules?.enabledModules.includes("TRICHOLOGY"));
  const [consentOpen, setConsentOpen] = useState(false);
  const [consent, setConsent] = useState(false);
  const [sessionOpen, setSessionOpen] = useState(false);

  const visit = useQuery({
    queryKey: ["appointment-visit", companyId, appointmentId],
    queryFn: async () => (await api.get<VisitView>(visitBase(companyId ?? "", appointmentId))).data,
    enabled: Boolean(companyId),
  });

  const openExam = (contactId: string, assessmentId: string) =>
    router.push(`/patients/${contactId}/tricoscopia?exame=${assessmentId}`);

  const startAssessment = useMutation({
    mutationFn: async () =>
      (
        await api.post<{ id: string; contactId: string }>(
          `${visitBase(companyId ?? "", appointmentId)}/assessment`,
          { consentGiven: consent },
        )
      ).data,
    onSuccess: (exam) => {
      setConsentOpen(false);
      queryClient.invalidateQueries();
      openExam(exam.contactId, exam.id);
    },
    onError: (e) => toast.error(errorMessage(e, "Não foi possível abrir o exame")),
  });

  const registerSession = useMutation({
    mutationFn: async () =>
      (await api.post<SessionResult>(`${visitBase(companyId ?? "", appointmentId)}/session`)).data,
    onSuccess: (result) => {
      setSessionOpen(false);
      queryClient.invalidateQueries();
      const total = result.completed.length + result.created.length;
      toast.success(`Sessão registrada: ${total} procedimento(s) realizado(s)`);
    },
    onError: (e) => toast.error(errorMessage(e, "Não foi possível registrar a sessão")),
  });

  const v = visit.data;
  if (!v || !v.contactId || v.status === "CANCELED") return null;
  const canAssess = trichology && can("trichology:write");
  const assessmentFirst = v.suggestion !== "SESSION";
  const assessLabel = v.assessmentId
    ? "Abrir exame"
    : v.suggestion === "REASSESSMENT"
      ? "Iniciar reavaliação"
      : "Iniciar avaliação";

  const assessButton = canAssess && (
    <Button
      key="assess"
      size="sm"
      variant={assessmentFirst ? "default" : "outline"}
      disabled={startAssessment.isPending}
      onClick={() =>
        v.assessmentId && v.contactId ? openExam(v.contactId, v.assessmentId) : setConsentOpen(true)
      }
    >
      <Microscope className="mr-1.5 h-4 w-4" />
      {assessLabel}
    </Button>
  );
  const sessionButton = can("contact:update") && v.status !== "COMPLETED" && (
    <Button
      key="session"
      size="sm"
      variant={assessmentFirst ? "outline" : "default"}
      disabled={registerSession.isPending}
      onClick={() => setSessionOpen(true)}
    >
      <ClipboardCheck className="mr-1.5 h-4 w-4" />
      Registrar sessão
    </Button>
  );

  return (
    <div className="space-y-2 rounded-md border p-3">
      <p className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">
        Atendimento
      </p>
      <div className="flex flex-wrap gap-2">
        {assessmentFirst ? [assessButton, sessionButton] : [sessionButton, assessButton]}
      </div>

      <Dialog open={consentOpen} onOpenChange={setConsentOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>
              {v.suggestion === "REASSESSMENT" ? "Iniciar reavaliação" : "Iniciar avaliação"}
            </DialogTitle>
            <DialogDescription>
              O exame usa a anamnese mais recente do paciente
              {v.suggestion === "REASSESSMENT" ? " e compara com o último exame publicado" : ""}.
            </DialogDescription>
          </DialogHeader>
          <label className="flex items-start gap-2 text-sm">
            <Checkbox
              checked={consent}
              onCheckedChange={(c) => setConsent(c === true)}
              aria-label="Consentimento do paciente"
            />
            O paciente autorizou o uso das imagens e dados de saúde neste exame, inclusive a análise
            por inteligência artificial sem dados que o identifiquem (LGPD, art. 11).
          </label>
          <DialogFooter>
            <Button
              onClick={() => startAssessment.mutate()}
              disabled={!consent || startAssessment.isPending}
            >
              {startAssessment.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
              Abrir exame
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={sessionOpen}
        onOpenChange={setSessionOpen}
        title="Registrar sessão?"
        description={
          v.procedures.length > 0
            ? `Marca como realizados: ${v.procedures.map((p) => p.name).join(", ")}. A consulta fica concluída.`
            : "Inclua os procedimentos da sessão no agendamento antes de registrar."
        }
        confirmLabel="Registrar sessão"
        cancelLabel="Voltar"
        onConfirm={() => registerSession.mutate()}
      />
    </div>
  );
}
