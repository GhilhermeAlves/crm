"use client";

import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Loader2, Send } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { cn } from "@/lib/utils";
import { AGENT_KEYS } from "../../hooks/useAgents";
import { AgentsService, agentsErrorMessage } from "../../services/agents.service";
import type { AgentProfile, SandboxMessage } from "../../types/agents.types";

/** Conversa de teste com a configuração salva: não envia nada ao WhatsApp. */
export function SandboxDialog({
  agent,
  open,
  onOpenChange,
}: {
  agent: AgentProfile;
  open: boolean;
  onOpenChange: (v: boolean) => void;
}) {
  const queryClient = useQueryClient();
  const [messages, setMessages] = useState<SandboxMessage[]>([]);
  const [text, setText] = useState("");
  const send = useMutation({
    mutationFn: (history: SandboxMessage[]) => AgentsService.sandbox(agent.id, history),
    onSuccess: (r, history) => {
      setMessages([...history, { role: "assistant", content: r.reply }]);
      queryClient.invalidateQueries({ queryKey: AGENT_KEYS.overview });
    },
    onError: (e: unknown) => {
      toast.error(agentsErrorMessage(e));
    },
  });

  const submit = () => {
    if (!text.trim() || send.isPending) return;
    const history: SandboxMessage[] = [...messages, { role: "user", content: text.trim() }];
    setMessages(history);
    setText("");
    send.mutate(history);
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>Testar {agent.name}</DialogTitle>
          <DialogDescription>
            Usa a configuração salva. Nenhuma mensagem é enviada a clientes.
          </DialogDescription>
        </DialogHeader>
        <div className="flex h-80 flex-col gap-2 overflow-auto rounded-lg bg-muted/40 p-3">
          {messages.length === 0 && (
            <p className="m-auto text-sm text-muted-foreground">
              Escreva como se fosse um cliente.
            </p>
          )}
          {messages.map((m, i) => (
            <p
              key={i}
              className={cn(
                "max-w-[80%] whitespace-pre-wrap rounded-lg px-3 py-2 text-sm",
                m.role === "user" ? "self-end bg-primary text-primary-foreground" : "bg-background",
              )}
            >
              {m.content}
            </p>
          ))}
          {send.isPending && <Loader2 className="h-4 w-4 animate-spin" />}
        </div>
        <form
          className="flex gap-2"
          onSubmit={(e) => {
            e.preventDefault();
            submit();
          }}
        >
          <Input
            value={text}
            placeholder="Mensagem do cliente"
            onChange={(e) => setText(e.target.value)}
          />
          <Button type="submit" size="icon" aria-label="Enviar" disabled={!text.trim()}>
            <Send className="h-4 w-4" />
          </Button>
        </form>
      </DialogContent>
    </Dialog>
  );
}
