"use client";

import { CheckCircle2, CircleDashed, Loader2, MessageSquare, Phone, Settings2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";
import { cn } from "@/lib/utils";
import { useAgentFromTemplate } from "../hooks/useAgents";
import { CATEGORY_LABELS, type AgentTemplate } from "../types/agents.types";
import { AgentAvatar } from "./AgentAvatar";

type Props = {
  template: AgentTemplate | null;
  onOpenChange: (open: boolean) => void;
  onUsed?: () => void;
};

function RuleBlock({
  icon,
  title,
  rules,
}: {
  icon: React.ReactNode;
  title: string;
  rules: string[];
}) {
  if (rules.length === 0) return null;
  return (
    <div className="space-y-1">
      <p className="flex items-center gap-1.5 text-sm font-semibold">
        {icon}
        {title}
      </p>
      <ul className="list-inside list-disc space-y-0.5 text-sm text-muted-foreground">
        {rules.map((r) => (
          <li key={r}>{r}</li>
        ))}
      </ul>
    </div>
  );
}

/** Gaveta de detalhes de uma IA pronta: exemplo, regras, dependências e encadeamento. */
export function TemplateDrawer({ template, onOpenChange, onUsed }: Props) {
  const use = useAgentFromTemplate();
  const t = template;

  return (
    <Sheet open={!!t} onOpenChange={onOpenChange}>
      <SheetContent className="w-full overflow-y-auto sm:max-w-lg">
        {t && (
          <>
            <SheetHeader>
              <div className="flex items-center gap-3">
                <AgentAvatar category={t.avatarCategory} avatarId={t.avatarId} />
                <div>
                  <SheetTitle>{t.name}</SheetTitle>
                  <SheetDescription>
                    {CATEGORY_LABELS[t.category]} · {t.description}
                  </SheetDescription>
                </div>
              </div>
            </SheetHeader>

            <div className="mt-4 space-y-5">
              <div className="space-y-2 rounded-lg bg-[#e5ddd5] p-3 dark:bg-muted">
                <p className="text-xs font-medium text-muted-foreground">Conversa de exemplo</p>
                {t.exampleConversation.map((m, i) => (
                  <div
                    key={i}
                    className={cn(
                      "max-w-[85%] rounded-lg px-3 py-1.5 text-sm shadow-sm",
                      m.from === "IA"
                        ? "ml-auto bg-[#dcf8c6] text-black dark:bg-emerald-900 dark:text-white"
                        : "bg-white text-black dark:bg-background dark:text-foreground",
                    )}
                  >
                    {m.text}
                  </div>
                ))}
              </div>

              <RuleBlock
                icon={<MessageSquare className="h-4 w-4" />}
                title="Na conversa"
                rules={t.rulesConversation}
              />
              <RuleBlock
                icon={<Settings2 className="h-4 w-4" />}
                title="No sistema"
                rules={t.rulesSystem}
              />
              <RuleBlock
                icon={<Phone className="h-4 w-4" />}
                title="Nas ligações"
                rules={t.rulesVoice}
              />

              <div className="space-y-1">
                <p className="text-sm font-semibold">O que ela precisa</p>
                <ul className="space-y-1">
                  {t.dependencies.map((d) => (
                    <li key={d.code} className="flex items-center gap-2 text-sm">
                      {d.connected ? (
                        <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                      ) : (
                        <CircleDashed className="h-4 w-4 text-amber-600" />
                      )}
                      {d.label}
                      {!d.connected && (
                        <Badge variant="outline" className="text-[10px]">
                          Falta conectar
                        </Badge>
                      )}
                    </li>
                  ))}
                </ul>
              </div>

              <div className="space-y-1">
                <p className="text-sm font-semibold">Quando ela termina</p>
                <p className="text-sm text-muted-foreground">
                  {t.nextTemplateName
                    ? `Passa a conversa para "${t.nextTemplateName}" (se você também usar essa IA).`
                    : "A conversa continua com ela."}
                </p>
              </div>
            </div>

            <SheetFooter className="mt-6 gap-2">
              <Button
                variant="outline"
                onClick={() =>
                  window.open(`/assistant?tab=conversa`, "_blank", "noopener,noreferrer")
                }
              >
                Testar antes
              </Button>
              <Button
                disabled={use.isPending}
                onClick={() =>
                  use.mutate(t.code, {
                    onSuccess: () => {
                      onOpenChange(false);
                      onUsed?.();
                    },
                  })
                }
              >
                {use.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
                Usar esta IA
              </Button>
            </SheetFooter>
          </>
        )}
      </SheetContent>
    </Sheet>
  );
}
