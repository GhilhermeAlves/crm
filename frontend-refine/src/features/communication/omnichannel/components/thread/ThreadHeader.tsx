import { ArrowLeft, Bot, Loader2, UserCheck, UserX } from "lucide-react";
import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { CONVERSATION_MODE_LABELS, type ConversationMode } from "../../types/omnichannel.types";
import { initials } from "../../utils/inbox";

type Props = {
  title: string;
  /** Telefone, mostrado embaixo quando o título é o nome. */
  phone: string;
  channelName?: string | null;
  contactLinked: boolean;
  mode: ConversationMode;
  unreadCount: number;
  /** Sem ele, os botões de assumir/retomar não aparecem (sem permissão). */
  onToggleMode?: () => void;
  modePending?: boolean;
  onIgnore?: () => void;
  /** No celular, volta para a lista. */
  onBack?: () => void;
};

export function ThreadHeader({
  title,
  phone,
  channelName,
  contactLinked,
  mode,
  unreadCount,
  onToggleMode,
  modePending = false,
  onIgnore,
  onBack,
}: Props) {
  const humanMode = mode === "HUMAN";
  const details = [
    channelName,
    title !== phone ? phone : null,
    contactLinked ? "Contato vinculado" : "Contato não vinculado",
  ].filter(Boolean);

  return (
    <div className="flex flex-wrap items-center justify-between gap-2 border-b px-3 py-2.5 sm:px-4">
      <div className="flex min-w-0 items-center gap-3">
        {onBack && (
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="h-8 w-8 shrink-0 md:hidden"
            aria-label="Voltar para a lista"
            onClick={onBack}
          >
            <ArrowLeft className="h-4 w-4" />
          </Button>
        )}
        <Avatar className="h-10 w-10 shrink-0">
          <AvatarFallback className="bg-primary/10 text-sm font-semibold text-primary">
            {initials(title)}
          </AvatarFallback>
        </Avatar>
        <div className="min-w-0">
          <p className="truncate font-semibold">{title}</p>
          <p className="truncate text-xs text-muted-foreground">{details.join(" · ")}</p>
        </div>
      </div>
      <div className="flex flex-wrap items-center gap-2">
        {humanMode ? (
          <Badge variant="destructive">{CONVERSATION_MODE_LABELS.HUMAN}</Badge>
        ) : (
          <Badge variant="outline" className="gap-1">
            <Bot className="h-3 w-3" aria-hidden />
            Com a IA
          </Badge>
        )}
        <Badge variant="secondary">
          {unreadCount > 0 ? `${unreadCount} não lida(s)` : "Em dia"}
        </Badge>
        {onToggleMode && (
          <Button
            type="button"
            variant={humanMode ? "outline" : "default"}
            size="sm"
            disabled={modePending}
            onClick={onToggleMode}
          >
            {modePending ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : humanMode ? (
              <Bot className="h-4 w-4" />
            ) : (
              <UserCheck className="h-4 w-4" />
            )}
            {humanMode ? "Retomar IA" : "Assumir manualmente"}
          </Button>
        )}
        {onIgnore && (
          <Button type="button" variant="outline" size="sm" onClick={onIgnore}>
            <UserX className="h-4 w-4" />
            Ignorar contato
          </Button>
        )}
      </div>
    </div>
  );
}
