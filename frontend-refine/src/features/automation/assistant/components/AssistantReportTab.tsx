"use client";

import { useState, type ReactNode } from "react";
import Link from "next/link";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";
import { useAiPermissions } from "@/features/automation/ai/hooks/useAi";
import { useAskedQuestions, useAssistantReport } from "../hooks/useAssistant";
import { askRoute, dateRange, dateTime, money } from "../lib/format";
import type {
  AssistantReport,
  QuestionFilter,
  ReportPeriod,
  StageDeals,
} from "../types/assistant.types";
import { Block, Empty } from "./Block";
import { HistoryReadingBlock } from "./HistoryReadingBlock";
import { HowWeCount } from "./HowWeCount";
import { QueryState } from "./QueryState";

const PERIODS: { value: ReportPeriod; label: string }[] = [
  { value: "WEEK", label: "Semana" },
  { value: "MONTH", label: "Mês" },
];

/** Aba Relatório: números do período, sem gastar crédito de IA. */
export function AssistantReportTab() {
  const [period, setPeriod] = useState<ReportPeriod>("WEEK");
  const [back, setBack] = useState(0);
  const query = useAssistantReport(period, back);
  const report = query.data;
  const { canManageAgentConfig } = useAiPermissions();
  const range = report ? dateRange(report.from, report.to) : "";
  const of = period === "WEEK" ? "da semana" : "do mês";

  return (
    <div className="w-full min-w-0 flex-1 space-y-4">
      <div className="flex w-full flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-1">
          <Button
            size="icon"
            variant="ghost"
            aria-label="Período anterior"
            onClick={() => setBack(back + 1)}
          >
            <ChevronLeft className="h-4 w-4" />
          </Button>
          <h2 className="text-xl font-semibold">{range || "Relatório"}</h2>
          <Button
            size="icon"
            variant="ghost"
            aria-label="Próximo período"
            disabled={back === 0}
            onClick={() => setBack(back - 1)}
          >
            <ChevronRight className="h-4 w-4" />
          </Button>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <div role="group" aria-label="Período" className="flex rounded-md border p-0.5">
            {PERIODS.map((option) => (
              <Button
                key={option.value}
                size="sm"
                variant={period === option.value ? "secondary" : "ghost"}
                aria-pressed={period === option.value}
                onClick={() => {
                  setPeriod(option.value);
                  setBack(0);
                }}
              >
                {option.label}
              </Button>
            ))}
          </div>
          <Button asChild size="sm" variant="outline">
            <Link href={askRoute(`O que devo melhorar na conta, olhando de ${range || "hoje"}?`)}>
              Perguntar ao assistente
            </Link>
          </Button>
        </div>
      </div>

      <QueryState query={query} />
      <div className="grid w-full grid-cols-1 gap-4 lg:grid-cols-2 xl:grid-cols-3">
        {report && (
          <>
            <ResultBlock report={report} of={of} />
            <AiWorkBlock report={report} of={of} />
            <NumbersBlock deals={report.deals} />
            {report.openQuestions && (
              <Block
                title={`Perguntas sem resposta ${period === "WEEK" ? "desta semana" : "deste mês"}`}
                description="O que os clientes perguntaram e o Agente de IA não soube responder."
              >
                {report.openQuestions.length === 0 ? (
                  <Empty>Nenhuma pergunta pendente. Todas foram respondidas.</Empty>
                ) : (
                  <ul className="max-h-72 w-full divide-y overflow-y-auto text-sm">
                    {report.openQuestions.map((item) => (
                      <li key={item.id} className="py-2">
                        <p>{item.question}</p>
                        <p className="text-xs text-muted-foreground">{dateTime(item.createdAt)}</p>
                      </li>
                    ))}
                  </ul>
                )}
                <Links items={[["Abrir Agentes de IA", ROUTES.SETTINGS_AGENTS]]} />
              </Block>
            )}
          </>
        )}
        {canManageAgentConfig && <HistoryReadingBlock />}
        <MyQuestionsBlock />
      </div>
    </div>
  );
}

function Links({ items }: { items: [string, string][] }) {
  return (
    <div className="flex w-full flex-wrap gap-x-4 gap-y-1 text-sm">
      {items.map(([label, href]) => (
        <Link key={label} href={href} className="font-medium text-primary hover:underline">
          {label}
        </Link>
      ))}
    </div>
  );
}

function Stat({ label, value, note }: { label: string; value: number; note?: ReactNode }) {
  return (
    <div className="flex w-full items-baseline justify-between gap-3 text-sm">
      <span className="text-muted-foreground">{label}</span>
      <span className="flex items-baseline gap-2">
        {note}
        <span className="text-lg font-semibold tabular-nums">{value}</span>
      </span>
    </div>
  );
}

function ResultBlock({ report, of }: { report: AssistantReport; of: string }) {
  const { answered, resumedDeals } = report;
  const percent = answered?.percent;
  const links: [string, string][] = [];
  if (answered) links.push(["Ver relatório de atendimento", ROUTES.LIVE]);
  if (resumedDeals !== null) links.push(["Ver negócios", ROUTES.PIPELINE]);
  return (
    <Block title={`Resultado ${of}`} description={report.latest ? "Até agora." : undefined}>
      {answered && (
        <Stat
          label="Clientes respondidos"
          value={answered.current}
          note={
            <span
              className={cn(
                "text-xs",
                percent && percent > 0 && "text-emerald-600",
                percent && percent < 0 && "text-destructive",
                !percent && "text-muted-foreground",
              )}
            >
              {percent == null
                ? "sem período anterior para comparar"
                : `${percent > 0 ? "+" : ""}${percent}% vs. período anterior`}
            </span>
          }
        />
      )}
      {resumedDeals !== null && <Stat label="Negócios retomados" value={resumedDeals} />}
      {!answered && resumedDeals === null && (
        <Empty>Você não tem acesso ao atendimento nem aos negócios.</Empty>
      )}
      <HowWeCount
        items={[
          {
            title: "Clientes respondidos",
            text:
              "clientes que esperavam e receberam resposta da equipe ou do Agente de IA. Cada um " +
              "conta uma vez no período; campanhas, fluxos e notas internas não contam.",
          },
          {
            title: "Negócios retomados",
            text: "negócios que mudaram de etapa depois de passar do prazo de parado.",
          },
        ]}
      />
      <Links items={links} />
    </Block>
  );
}

function AiWorkBlock({ report, of }: { report: AssistantReport; of: string }) {
  const { agent, actions, taughtAnswers } = report;
  return (
    <Block title={`O que a IA fez ${of === "da semana" ? "na semana" : "no mês"}`}>
      {agent && (
        <div className="w-full space-y-1">
          <p className="text-sm font-medium">Agente de IA</p>
          <Stat label="Conversas atendidas" value={agent.conversations} />
          <Stat label="Resolvidas sem passar para pessoa" value={agent.resolved} />
          <Stat label="Passadas para uma pessoa" value={agent.handedOff} />
          <Stat label="Respostas ensinadas" value={taughtAnswers ?? 0} />
        </div>
      )}
      <div className="w-full space-y-1">
        <p className="text-sm font-medium">Assistente, com confirmação de uma pessoa</p>
        <Stat label="Tarefas criadas" value={actions.tasks} />
        <Stat label="Compromissos marcados" value={actions.scheduled} />
        <Stat label="Compromissos remarcados" value={actions.rescheduled} />
        <Stat label="Campanhas montadas" value={0} />
        <Stat label="Fluxos montados" value={0} />
      </div>
      <HowWeCount
        items={[
          {
            title: "Agente de IA",
            text:
              "conversas em que o agente escreveu no período. Resolvida é a que foi encerrada sem " +
              "ninguém da equipe assumir ou responder. Resposta ensinada que foi desfeita não conta.",
          },
          {
            title: "Assistente",
            text:
              "só o que alguém confirmou. Tarefa ou compromisso apagado ou cancelado depois sai da " +
              "conta. O assistente ainda não monta campanhas nem fluxos, por isso ficam em zero.",
          },
        ]}
      />
      <Links
        items={[
          ["Abrir Agentes de IA", ROUTES.SETTINGS_AGENTS],
          ["Abrir tarefas", ROUTES.TASKS],
          ["Abrir agenda", ROUTES.AGENDA],
          ["Abrir campanhas", ROUTES.CAMPAIGNS],
          ["Abrir fluxos", ROUTES.WORKFLOWS],
        ]}
      />
    </Block>
  );
}

function NumbersBlock({ deals }: { deals: StageDeals[] | null }) {
  const sum = (pick: (deal: StageDeals) => number) =>
    (deals ?? []).reduce((total, deal) => total + pick(deal), 0);
  return (
    <Block title="Números da conta" description="Situação de agora. Não gasta crédito de IA.">
      <div className="w-full space-y-1">
        <p className="text-sm font-medium">CSAT</p>
        <Empty>O CRM ainda não pergunta a satisfação dos clientes.</Empty>
      </div>
      <div className="w-full space-y-1">
        <p className="text-sm font-medium">Metas do mês</p>
        <Empty>O CRM ainda não tem cadastro de metas.</Empty>
      </div>
      {deals && (
        <div className="w-full space-y-2">
          <p className="text-sm font-medium">Negócios em aberto e parados</p>
          {deals.length === 0 ? (
            <Empty>Nenhum negócio em aberto.</Empty>
          ) : (
            <div className="w-full overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="border-b text-left text-xs text-muted-foreground">
                    <th className="py-1 pr-2 font-medium">Funil / etapa</th>
                    <th className="py-1 pr-2 text-right font-medium">Em aberto</th>
                    <th className="py-1 text-right font-medium">Parados</th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {deals.map((deal) => (
                    <tr key={`${deal.pipeline}-${deal.stage}`}>
                      <td className="py-1 pr-2">
                        {deal.pipeline} / {deal.stage}
                      </td>
                      <Amount count={deal.open} value={deal.openValue} />
                      <Amount count={deal.stale} value={deal.staleValue} />
                    </tr>
                  ))}
                  <tr className="font-semibold">
                    <td className="py-1 pr-2">Total</td>
                    <Amount count={sum((d) => d.open)} value={sum((d) => d.openValue)} />
                    <Amount count={sum((d) => d.stale)} value={sum((d) => d.staleValue)} />
                  </tr>
                </tbody>
              </table>
            </div>
          )}
          <HowWeCount
            items={[
              {
                text:
                  "só negócios em aberto; ganhos e perdidos ficam de fora. Parado é o que passou do " +
                  "prazo da etapa ou do funil (7 dias quando nenhum foi definido), e o valor parado " +
                  "soma só esses.",
              },
            ]}
          />
          <Links items={[["Abrir relatório de vendas", ROUTES.REPORTS_REVENUE]]} />
        </div>
      )}
    </Block>
  );
}

function Amount({ count, value }: { count: number; value: number }) {
  return (
    <td className="whitespace-nowrap py-1 pr-2 text-right tabular-nums last:pr-0">
      {count} <span className="text-xs text-muted-foreground">({money(value)})</span>
    </td>
  );
}

const FILTERS: { value: QuestionFilter; label: string }[] = [
  { value: "ALL", label: "Todas" },
  { value: "UNANSWERED", label: "O que eu não soube" },
  { value: "DISLIKED", label: "Não gostei" },
];

function MyQuestionsBlock() {
  const [filter, setFilter] = useState<QuestionFilter>("ALL");
  const query = useAskedQuestions(filter);
  return (
    <Block title="Minhas perguntas ao assistente">
      <div role="group" aria-label="Filtrar perguntas" className="flex flex-wrap gap-2">
        {FILTERS.map((option) => (
          <Button
            key={option.value}
            size="sm"
            variant={filter === option.value ? "secondary" : "outline"}
            aria-pressed={filter === option.value}
            onClick={() => setFilter(option.value)}
          >
            {option.label}
          </Button>
        ))}
      </div>
      <QueryState query={query} />
      {query.data?.length === 0 && <Empty>Nenhuma pergunta aqui.</Empty>}
      {!!query.data?.length && (
        <ul className="max-h-72 w-full divide-y overflow-y-auto text-sm">
          {query.data.map((item) => (
            <li key={item.id}>
              <Link
                href={`${ROUTES.ASSISTANT}/${item.conversationId}`}
                className="block w-full py-2 hover:bg-accent"
              >
                <span className="line-clamp-2">{item.question}</span>
                <span className="text-xs text-muted-foreground">{dateTime(item.askedAt)}</span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </Block>
  );
}
