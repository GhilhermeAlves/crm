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
};

/** Vincula números de WhatsApp a um agente. Número sem vínculo usa o agente padrão. */
export function ChannelLinkDialog({ open, onOpenChange, agent, agents, channels }: Props) {
  const link = useLinkChannel();
  const whatsapp = channels.filter((c) => c.type === "WHATSAPP");
  const nameOf = (id: string | null) => agents.find((a) => a.id === id)?.name;

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-lg">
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
                  className="flex items-center justify-between gap-2 rounded-lg border p-3"
                >
                  <div className="flex min-w-0 items-center gap-2">
                    <Smartphone className="h-4 w-4 shrink-0 text-muted-foreground" />
                    <div className="min-w-0">
                      <p className="truncate text-sm font-medium">{c.name}</p>
                      <p className="truncate text-xs text-muted-foreground">
                        {c.externalId ?? "—"} ·{" "}
                        {c.agentProfileId
                          ? `Agente: ${nameOf(c.agentProfileId) ?? "—"}`
                          : "Usa o agente padrão"}
                      </p>
                    </div>
                    {c.status !== "ACTIVE" && <Badge variant="outline">{c.status}</Badge>}
                  </div>
                  <Button
                    size="sm"
                    variant={mine ? "outline" : "default"}
                    disabled={link.isPending || !agent}
                    onClick={() =>
                      agent &&
                      link.mutate({ channelId: c.id, agentProfileId: mine ? null : agent.id })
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
