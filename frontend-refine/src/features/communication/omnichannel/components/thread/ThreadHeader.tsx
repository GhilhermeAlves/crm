import type { ReactNode } from "react";
import { t } from "@/i18n";
import {
  AlarmClock,
  ArrowLeft,
  Bot,
  CheckCircle2,
  Loader2,
  PanelRight,
  Search,
  Timer,
  User,
  UserCheck,
  Users,
  UserX,
} from "lucide-react";
import { Avatar, AvatarFallback, AvatarImage } from "@/components/ui/avatar";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  CONVERSATION_MODE_LABELS,
  type ConversationMode,
  type ConversationSla,
  type InboxQueue,
} from "../../types/omnichannel.types";
import { useNow } from "../../hooks/useOmnichannel";
import { slaStatus } from "../../utils/sla";
import { SlaBadge } from "../inbox/SlaBadge";
import { QueueSelect } from "../inbox/QueueSelect";
import { formatWait, initials } from "../../utils/inbox";

type Props = {
  title: string;
  /** Telefone, mostrado embaixo quando o título é o nome. */
  phone: string;
  avatarUrl?: string | null;
  channelName?: string | null;
  queueName?: string | null;
  /** Com filas e onMoveQueue, a fila vira um seletor para transferir a conversa. */
  queues?: InboxQueue[];
  queueId?: string | null;
  onMoveQueue?: (queueId: string | null) => void;
  contactLinked: boolean;
  /** Conversa de grupo: ícone próprio e sem os botões da IA. */
  isGroup?: boolean;
  mode: ConversationMode;
  unreadCount: number;
  /** Minutos até a 1ª resposta; null = ainda sem resposta; undefined = não mostra. */
  firstResponseMinutes?: number | null;
  /** Prazo do protocolo aberto. */
  sla?: ConversationSla | null;
  /** Mostra o chip do responsável. */
  showOwner?: boolean;
  assigneeName?: string | null;
  hasAssignee?: boolean;
  /** Sem ele, os botões de assumir/retomar não aparecem (sem permissão). */
  onToggleMode?: () => void;
  modePending?: boolean;
  /** Sem ele, o botão Resolver não aparece (sem permissão ou já resolvida). */
  onResolve?: () => void;
  resolvePending?: boolean;
  /** Sem ele, o botão Adiar não aparece (sem permissão ou resolvida). */
  onSnooze?: () => void;
  /** Texto do prazo quando a conversa está adiada. */
  snoozedLabel?: string | null;
  /** Abre ou fecha a pesquisa nas mensagens. */
  onToggleSearch?: () => void;
  searchOpen?: boolean;
  /** Mostra ou recolhe o painel do contato. */
  onToggleContact?: () => void;
  onIgnore?: () => void;
  /** Menus Encaminhar e Opções. */
  actions?: ReactNode;
  /** No celular, volta para a lista. */
  onBack?: () => void;
};

function LiveSla({ sla }: { sla: ConversationSla }) {
  const status = slaStatus(sla, useNow());
  return status && <SlaBadge status={status} className="px-2 py-1 text-xs" />;
}

export function ThreadHeader({
  title,
  phone,
  avatarUrl,
  channelName,
  queueName,
  queues = [],
  queueId,
  onMoveQueue,
  contactLinked,
  isGroup = false,
  mode,
  unreadCount,
  firstResponseMinutes,
  sla,
  showOwner = false,
  assigneeName,
  hasAssignee = false,
  onToggleMode,
  modePending = false,
  onResolve,
  resolvePending = false,
  onSnooze,
  snoozedLabel,
  onToggleSearch,
  onToggleContact,
  searchOpen = false,
  onIgnore,
  actions,
  onBack,
}: Props) {
  const humanMode = mode === "HUMAN";
  const queuePicker = !!onMoveQueue && queues.length > 0;
  const details = [
    channelName,
    queuePicker ? null : queueName,
    !isGroup && title !== phone ? phone : null,
    isGroup
      ? t("conv.groupNoAi")
      : contactLinked
        ? t("conv.contact.linked")
        : t("conv.contact.unlinked"),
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
            aria-label={t("conv.back")}
            onClick={onBack}
          >
            <ArrowLeft className="h-4 w-4" />
          </Button>
        )}
        <Avatar className="h-10 w-10 shrink-0">
          {avatarUrl && <AvatarImage src={avatarUrl} alt="" />}
          <AvatarFallback className="bg-primary/10 text-sm font-semibold text-primary">
            {isGroup ? <Users className="h-4 w-4" aria-label={t("conv.group")} /> : initials(title)}
          </AvatarFallback>
        </Avatar>
        <div className="min-w-0">
          <p className="truncate font-semibold">{title}</p>
          <p className="truncate text-xs text-muted-foreground">{details.join(" · ")}</p>
        </div>
      </div>
      <div className="flex flex-wrap items-center gap-2">
        {queuePicker && (
          <QueueSelect
            queues={queues}
            value={queueId ?? ""}
            onChange={(id) => onMoveQueue(id || null)}
            ariaLabel={t("conv.sector")}
            className="h-8 text-xs"
          />
        )}
        {sla && <LiveSla sla={sla} />}
        {firstResponseMinutes !== undefined && (firstResponseMinutes !== null || !sla) && (
          <Badge variant="outline" className="gap-1 font-normal">
            <Timer className="h-3 w-3" aria-hidden />
            {firstResponseMinutes === null
              ? t("conv.sla.none")
              : t("conv.sla.first", { time: formatWait(firstResponseMinutes) })}
          </Badge>
        )}
        {showOwner && (
          <Badge
            variant={hasAssignee ? "secondary" : "outline"}
            className={hasAssignee ? "gap-1" : "gap-1 border-orange-300 text-orange-700"}
          >
            <User className="h-3 w-3" aria-hidden />
            {hasAssignee ? assigneeName || t("conv.origin.agent") : t("conv.owner.none")}
          </Badge>
        )}
        {snoozedLabel && (
          <Badge variant="secondary" className="gap-1">
            <AlarmClock className="h-3 w-3" aria-hidden />
            {t("conv.snoozedUntil", { time: snoozedLabel })}
          </Badge>
        )}
        {humanMode ? (
          <Badge variant="destructive">{CONVERSATION_MODE_LABELS.HUMAN}</Badge>
        ) : (
          <Badge variant="outline" className="gap-1">
            <Bot className="h-3 w-3" aria-hidden />
            {t("inbox.tab.ai")}
          </Badge>
        )}
        <Badge variant="secondary">
          {unreadCount > 0 ? t("inbox.unread", { n: unreadCount }) : t("inbox.upToDate")}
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
            {humanMode ? t("conv.status.returnBot") : t("conv.takeover")}
          </Button>
        )}
        {onSnooze && (
          <Button type="button" variant="outline" size="sm" onClick={onSnooze}>
            <AlarmClock className="h-4 w-4" />
            {t("conv.status.snooze")}
          </Button>
        )}
        {onResolve && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={resolvePending}
            onClick={onResolve}
          >
            {resolvePending ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <CheckCircle2 className="h-4 w-4" />
            )}
            {t("conv.resolve")}
          </Button>
        )}
        {actions}
        {onToggleSearch && (
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="h-8 w-8"
            aria-label={t("conv.find")}
            title={t("conv.find")}
            aria-pressed={searchOpen}
            onClick={onToggleSearch}
          >
            <Search className="h-4 w-4" />
          </Button>
        )}
        {onToggleContact && (
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="h-8 w-8"
            aria-label={t("panel.contactData")}
            title={t("panel.contactData")}
            onClick={onToggleContact}
          >
            <PanelRight className="h-4 w-4" />
          </Button>
        )}
        {onIgnore && (
          <Button type="button" variant="outline" size="sm" onClick={onIgnore}>
            <UserX className="h-4 w-4" />
            {t("conv.ignore")}
          </Button>
        )}
      </div>
    </div>
  );
}
