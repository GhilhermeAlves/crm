"use client";

import { useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import {
  Copy,
  Download,
  Link2,
  MoreHorizontal,
  Pencil,
  Power,
  Star,
  Trash2,
  Workflow,
} from "lucide-react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { ROUTES } from "@/lib/constants";
import {
  useDeleteAgent,
  useDuplicateAgent,
  useMakeDefaultAgent,
  useSetAgentStatus,
} from "../hooks/useAgents";
import { agentsErrorMessage, downloadAgentJson } from "../services/agents.service";
import type { AgentChannel, AgentProfile, AgentStatus } from "../types/agents.types";
import { ActivationDialog } from "./ActivationDialog";
import { AgentAvatar } from "./AgentAvatar";
import { ChannelLinkDialog } from "./ChannelLinkDialog";
import { DeactivationDialog } from "./DeactivationDialog";
import { AgentStatusBadge, statusOf } from "./StatusBadge";

type Props = {
  agents: AgentProfile[];
  channels: AgentChannel[];
  search?: string;
  statusFilter?: AgentStatus | "TODOS";
};

/** Filtra por nome/descrição e status. */
export function filterAgents(
  agents: AgentProfile[],
  search: string,
  status: AgentStatus | "TODOS",
): AgentProfile[] {
  const q = search.trim().toLowerCase();
  return agents.filter(
    (a) =>
      (status === "TODOS" || statusOf(a) === status) &&
      (!q || a.name.toLowerCase().includes(q) || (a.description ?? "").toLowerCase().includes(q)),
  );
}

export function agentDetailHref(id: string) {
  return `${ROUTES.SETTINGS_AGENTS}/${id}`;
}

/** Tabela "Agentes de IA": status, conversas, resolvidas pela IA e ações. */
export function MyAgentsTab({ agents, channels, search = "", statusFilter = "TODOS" }: Props) {
  const router = useRouter();
  const setStatus = useSetAgentStatus();
  const duplicate = useDuplicateAgent();
  const makeDefault = useMakeDefaultAgent();
  const remove = useDeleteAgent();
  const [activating, setActivating] = useState<AgentProfile | null>(null);
  const [linking, setLinking] = useState<AgentProfile | null>(null);
  const [deactivating, setDeactivating] = useState<AgentProfile | null>(null);
  /** Modal que abriu o de vincular: ao fechar, volta para ele com o mesmo agente. */
  const [returnTo, setReturnTo] = useState<"activate" | "deactivate" | null>(null);
  const [deleting, setDeleting] = useState<AgentProfile | null>(null);
  const rows = useMemo(
    () => filterAgents(agents, search, statusFilter),
    [agents, search, statusFilter],
  );

  if (agents.length === 0) {
    return (
      <p className="py-12 text-center text-sm text-muted-foreground">
        Nenhum agente ainda. Crie um do zero ou escolha uma IA pronta.
      </p>
    );
  }

  const exportAgent = async (agent: AgentProfile) => {
    try {
      await downloadAgentJson(agent);
    } catch (error) {
      toast.error(agentsErrorMessage(error));
    }
  };

  return (
    <>
      <div className="rounded-lg border">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>Agente de IA</TableHead>
              <TableHead>Status</TableHead>
              <TableHead className="text-right">Conversas (30d)</TableHead>
              <TableHead className="text-right">Resolvidas pela IA</TableHead>
              <TableHead className="w-10" />
            </TableRow>
          </TableHeader>
          <TableBody>
            {rows.length === 0 && (
              <TableRow>
                <TableCell colSpan={5} className="py-8 text-center text-sm text-muted-foreground">
                  Nenhum agente encontrado.
                </TableCell>
              </TableRow>
            )}
            {rows.map((agent) => {
              const status = statusOf(agent);
              const intents = agent.settings?.intents.length ?? 0;
              const conversations = agent.conversations30d ?? 0;
              const resolved = agent.resolvedByAi ?? 0;
              return (
                <TableRow
                  key={agent.id}
                  className="cursor-pointer"
                  onClick={() => router.push(agentDetailHref(agent.id))}
                >
                  <TableCell>
                    <div className="flex items-center gap-3">
                      <AgentAvatar category={agent.avatarCategory} avatarId={agent.avatarId} />
                      <div className="min-w-0">
                        <p className="flex items-center gap-2 font-medium">
                          {agent.name}
                          {agent.isDefault && <Badge variant="secondary">Padrão</Badge>}
                        </p>
                        <p className="text-xs text-muted-foreground">
                          {agent.settings?.modelName ?? "gpt-4o-mini"} · {intents}{" "}
                          {intents === 1 ? "intenção" : "intenções"}
                          {agent.channels.length > 0 &&
                            ` · ${agent.channels.map((c) => c.name).join(", ")}`}
                        </p>
                      </div>
                    </div>
                  </TableCell>
                  <TableCell>
                    <AgentStatusBadge status={status} />
                  </TableCell>
                  <TableCell className="text-right tabular-nums">
                    {conversations.toLocaleString("pt-BR")}
                  </TableCell>
                  <TableCell className="text-right tabular-nums">
                    {resolved.toLocaleString("pt-BR")}
                    {conversations > 0 && (
                      <span className="ml-1 text-xs text-muted-foreground">
                        ({Math.round((resolved * 100) / conversations)}%)
                      </span>
                    )}
                  </TableCell>
                  <TableCell onClick={(e) => e.stopPropagation()}>
                    <DropdownMenu>
                      <DropdownMenuTrigger asChild>
                        <Button size="icon" variant="ghost" aria-label={`Ações de ${agent.name}`}>
                          <MoreHorizontal className="h-4 w-4" />
                        </Button>
                      </DropdownMenuTrigger>
                      <DropdownMenuContent align="end">
                        <DropdownMenuItem onClick={() => router.push(agentDetailHref(agent.id))}>
                          <Pencil className="mr-2 h-4 w-4" />
                          Editar
                        </DropdownMenuItem>
                        {status !== "LIGADO" && (
                          <DropdownMenuItem onClick={() => setActivating(agent)}>
                            <Power className="mr-2 h-4 w-4" />
                            Ligar
                          </DropdownMenuItem>
                        )}
                        {status !== "SO_EM_FLUXOS" && !agent.isDefault && (
                          <DropdownMenuItem
                            onClick={() =>
                              setStatus.mutate({ id: agent.id, status: "SO_EM_FLUXOS" })
                            }
                          >
                            <Workflow className="mr-2 h-4 w-4" />
                            Usar só em fluxos
                          </DropdownMenuItem>
                        )}
                        {status === "LIGADO" && (
                          <DropdownMenuItem onClick={() => setDeactivating(agent)}>
                            <Power className="mr-2 h-4 w-4" />
                            Desligar
                          </DropdownMenuItem>
                        )}
                        {agent.category !== "EMAIL" && (
                          <DropdownMenuItem onClick={() => setLinking(agent)}>
                            <Link2 className="mr-2 h-4 w-4" />
                            Vincular número
                          </DropdownMenuItem>
                        )}
                        <DropdownMenuItem onClick={() => duplicate.mutate(agent.id)}>
                          <Copy className="mr-2 h-4 w-4" />
                          Duplicar
                        </DropdownMenuItem>
                        <DropdownMenuItem onClick={() => void exportAgent(agent)}>
                          <Download className="mr-2 h-4 w-4" />
                          Exportar
                        </DropdownMenuItem>
                        {!agent.isDefault && (
                          <DropdownMenuItem onClick={() => makeDefault.mutate(agent.id)}>
                            <Star className="mr-2 h-4 w-4" />
                            Tornar padrão
                          </DropdownMenuItem>
                        )}
                        {!agent.isDefault && (
                          <>
                            <DropdownMenuSeparator />
                            <DropdownMenuItem
                              className="text-destructive"
                              onClick={() => setDeleting(agent)}
                            >
                              <Trash2 className="mr-2 h-4 w-4" />
                              Excluir
                            </DropdownMenuItem>
                          </>
                        )}
                      </DropdownMenuContent>
                    </DropdownMenu>
                  </TableCell>
                </TableRow>
              );
            })}
          </TableBody>
        </Table>
      </div>

      <ActivationDialog
        agent={activating}
        onOpenChange={(open) => !open && setActivating(null)}
        onResolve={(code) => {
          const target = activating;
          setActivating(null);
          if (!target) return;
          if (code === "NO_CHANNEL") {
            setReturnTo("activate");
            setLinking(target);
          } else if (code === "NO_MAIL") router.push(ROUTES.SETTINGS_EMAIL);
          else router.push(agentDetailHref(target.id));
        }}
      />
      <DeactivationDialog
        agent={deactivating}
        channels={channels}
        onOpenChange={(open) => !open && setDeactivating(null)}
        onUnlink={() => {
          const target = deactivating;
          setDeactivating(null);
          setReturnTo("deactivate");
          setLinking(target);
        }}
      />
      <ChannelLinkDialog
        open={!!linking}
        onOpenChange={(open) => {
          if (open) return;
          const target = linking;
          setLinking(null);
          if (returnTo === "activate") setActivating(target);
          if (returnTo === "deactivate") setDeactivating(target);
          setReturnTo(null);
        }}
        agent={linking}
        agents={agents}
        channels={channels}
      />
      <AlertDialog open={!!deleting} onOpenChange={(open) => !open && setDeleting(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Excluir {deleting?.name}?</AlertDialogTitle>
            <AlertDialogDescription>
              Os números vinculados a ele voltam a usar o agente padrão. Não dá para desfazer.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancelar</AlertDialogCancel>
            <AlertDialogAction
              onClick={() =>
                deleting && remove.mutate(deleting.id, { onSettled: () => setDeleting(null) })
              }
            >
              Excluir
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  );
}
