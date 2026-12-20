"use client";

import { Smartphone } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Badge } from "@/components/ui/badge";
import { useLinkChannel } from "../hooks/useAgents";
import type { AgentChannel, AgentProfile } from "../types/agents.types";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  agent: AgentProfile | null;
  agents: AgentProfile[];
  channels: AgentChannel[];
  /** Depois de vincular ou desvincular: o modal fecha e quem abriu continua (ex.: volta ao Ligar). */
  onLinked?: () => void;
};

/** Vincula números de WhatsApp a um agente. Número sem vínculo usa o agente padrão. */
export function ChannelLinkDialog({
  open,
  onOpenChange,
  agent,
  agents,
  channels,
  onLinked,
}: Props) {
  const link = useLinkChannel();
  const whatsapp = channels.filter((c) => c.type === "WHATSAPP");
  const nameOf = (id: string | null) => agents.find((a) => a.id === id)?.name;

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] w-[95vw] max-w-lg overflow-y-auto overflow-x-hidden">
        <DialogHeader>
          <DialogTitle>Vincular número a {agent?.name}</DialogTitle>
          <DialogDescription>
            Cada número de WhatsApp responde com um agente. Número sem vínculo usa o agente padrão.
          </DialogDescription>
        </DialogHeader>
        {whatsapp.length === 0 ? (
          <p className="py-6 text-center text-sm text-muted-foreground">
            Nenhum número de WhatsApp conectado ainda.
          </p>
        ) : (
          <ul className="space-y-2">
            {whatsapp.map((c) => {
              const mine = agent && c.agentProfileId === agent.id;
              return (
                <li
                  key={c.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-lg border p-3"
                >
                  <div className="flex min-w-0 flex-1 items-start gap-2">
                    <Smartphone className="mt-0.5 h-4 w-4 shrink-0 text-muted-foreground" />
                    <div className="min-w-0 flex-1">
                      <p className="break-words text-sm font-medium">
                        {c.name}
                        {c.status !== "ACTIVE" && (
                          <Badge variant="outline" className="ml-2">
                            {c.status}
                          </Badge>
                        )}
                      </p>
                      <p className="text-xs text-muted-foreground">
                        {c.agentProfileId
                          ? `Agente: ${nameOf(c.agentProfileId) ?? "—"}`
                          : "Usa o agente padrão"}
                      </p>
                      {c.externalId && (
                        <p className="break-all text-xs text-muted-foreground/80">{c.externalId}</p>
                      )}
                    </div>
                  </div>
                  <Button
                    size="sm"
                    variant={mine ? "outline" : "default"}
                    disabled={link.isPending || !agent}
                    onClick={() =>
                      agent &&
                      link.mutate(
                        { channelId: c.id, agentProfileId: mine ? null : agent.id },
                        {
                          onSuccess: () => {
                            onOpenChange(false);
                            onLinked?.();
                          },
                        },
                      )
                    }
                  >
                    {mine ? "Desvincular" : "Vincular"}
                  </Button>
                </li>
              );
            })}
          </ul>
        )}
      </DialogContent>
    </Dialog>
  );
}
