import type { StageTemplate } from "../types/pipeline.types";

export type PipelineTemplate = {
  key: string;
  name: string;
  group: "MANAGEMENT" | "SEGMENT";
  stages: string[];
};

const COLORS = ["#3b82f6", "#8b5cf6", "#f59e0b", "#10b981", "#ec4899", "#14b8a6", "#f97316"];

export const PIPELINE_TEMPLATES: PipelineTemplate[] = [
  {
    key: "sales",
    name: "Vendas",
    group: "MANAGEMENT",
    stages: ["Novo", "Qualificação", "Proposta", "Negociação", "Fechamento"],
  },
  {
    key: "onboarding",
    name: "Onboarding",
    group: "MANAGEMENT",
    stages: ["Boas-vindas", "Configuração", "Treinamento", "Ativo", "Concluído"],
  },
  {
    key: "cs",
    name: "Pós-venda / CS",
    group: "MANAGEMENT",
    stages: ["Novo cliente", "Acompanhamento", "Renovação", "Concluído"],
  },
  {
    key: "support",
    name: "Suporte",
    group: "MANAGEMENT",
    stages: ["Novo chamado", "Em análise", "Aguardando cliente", "Resolvido"],
  },
  {
    key: "billing",
    name: "Cobrança",
    group: "MANAGEMENT",
    stages: ["A vencer", "Vencida", "Negociação", "Pago"],
  },
  {
    key: "blank",
    name: "Em branco",
    group: "MANAGEMENT",
    stages: ["Novo", "Em andamento", "Concluído"],
  },
  {
    key: "clinic",
    name: "Clínica",
    group: "SEGMENT",
    stages: ["Agendado", "Avaliação", "Tratamento", "Retorno", "Concluído"],
  },
  {
    key: "scheduling",
    name: "Agendamentos",
    group: "SEGMENT",
    stages: ["Novo", "Em contato", "Agendado", "Atendido"],
  },
  {
    key: "aesthetics",
    name: "Estética",
    group: "SEGMENT",
    stages: ["Interesse", "Avaliação", "Orçamento", "Sessões", "Manutenção"],
  },
  {
    key: "trichology",
    name: "Tricologia",
    group: "SEGMENT",
    stages: ["Primeira consulta", "Exames", "Protocolo", "Acompanhamento", "Alta"],
  },
];

/** Probabilidade crescente da primeira à última etapa; cores em sequência. */
export function templateStages(template: PipelineTemplate): StageTemplate[] {
  const n = template.stages.length;
  return template.stages.map((name, i) => ({
    name,
    color: COLORS[i % COLORS.length],
    probability: Math.round(((i + 1) / n) * 90),
  }));
}
