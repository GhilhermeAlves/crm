import type { AnamnesisModel } from "@/features/masterdata/anamnesis/types/anamnesis.types";

export type PatientAnamnesisStatus = "DRAFT" | "COMPLETED";

/**
 * Resposta de uma pergunta, no formato do backend: valor livre (texto, número,
 * "YES"/"NO", lista de valores das opções) e complemento opcional.
 */
export type PatientAnamnesisAnswer = {
  value: unknown;
  complement: string | null;
};

/** Respostas indexadas pelo id da pergunta (Map<UUID, ...> no backend). */
export type PatientAnamnesisAnswers = Record<string, PatientAnamnesisAnswer>;

export type PatientAnamnesisResponse = {
  id: string;
  contactId: string;
  modelId: string;
  modelName: string;
  modelVersion: number;
  status: PatientAnamnesisStatus;
  answers: PatientAnamnesisAnswers | null;
  snapshot: AnamnesisModel;
  alerts: string[];
  createdBy: string | null;
  createdByName: string | null;
  completedBy: string | null;
  completedByName: string | null;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
  /** Valores do cadastro para perguntas vinculadas (só em rascunho). */
  prefill?: Record<string, unknown>;
};

/** Respostas iniciais: o que já foi salvo vence o que vem do cadastro. */
export function withPrefill(
  answers: PatientAnamnesisAnswers | null | undefined,
  prefill: Record<string, unknown> | null | undefined,
  model?: AnamnesisModel | null,
): PatientAnamnesisAnswers {
  const out: PatientAnamnesisAnswers = {};
  Object.entries(prefill ?? {}).forEach(([id, value]) => {
    if (value !== null && value !== undefined && value !== "")
      out[id] = { value, complement: null };
  });
  const merged = { ...out, ...(answers ?? {}) };
  return model ? withDerivedAge(merged, model) : merged;
}

/** Pergunta "Idade" vazia recebe a idade calculada pela data de nascimento vinculada. */
export function withDerivedAge(
  answers: PatientAnamnesisAnswers,
  model: AnamnesisModel,
): PatientAnamnesisAnswers {
  const questions = (model.sections ?? []).flatMap((s) => s.questions ?? []);
  const birthQ = questions.find((q) => q.binding === "PERSON_BIRTH_DATE");
  const birth = birthQ ? answers[birthQ.id]?.value : null;
  if (typeof birth !== "string" || !/^\d{4}-\d{2}-\d{2}/.test(birth)) return answers;
  const ageQ = questions.find(
    (q) =>
      !q.binding &&
      q.text
        .normalize("NFD")
        .replace(/[\u0300-\u036f]/g, "")
        .trim()
        .toLowerCase()
        .replace(/[:?]$/, "") === "idade",
  );
  if (!ageQ) return answers;
  const current = answers[ageQ.id]?.value;
  if (current !== null && current !== undefined && current !== "") return answers;
  const [y, m, d] = birth.slice(0, 10).split("-").map(Number);
  const now = new Date();
  let age = now.getFullYear() - y;
  if (now.getMonth() + 1 < m || (now.getMonth() + 1 === m && now.getDate() < d)) age -= 1;
  if (age < 0 || age > 130) return answers;
  const value = ageQ.type === "NUMBER" ? age : String(age);
  return { ...answers, [ageQ.id]: { value, complement: null } };
}

export type StartPatientAnamnesisRequest = {
  modelId: string;
};

export type SavePatientAnamnesisRequest = {
  answers: PatientAnamnesisAnswers;
  complete: boolean;
};
