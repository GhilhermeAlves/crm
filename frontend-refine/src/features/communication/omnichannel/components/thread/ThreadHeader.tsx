import type { ReactNode } from "react";
import { t } from "@/i18n";
import { LionIcon } from "../inbox/TabIcons";
import {
  AlarmClock,
  ArrowLeft,
  CheckCircle2,
  Loader2,
  PanelRight,
  Search,
  Timer,
  User,
  UserCheck,
  Users,
} from "lucide-react";
import { Avatar, AvatarFallback, AvatarImage } from "@/components/ui/avatar";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  type ConversationMode,
  type ConversationSla,
  type InboxQueue,
  agentLabel,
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
  /** Agente de IA que atende agora (nome completo). */
  agentName?: string | null;
  /** Minutos até a 1ª resposta; null = ainda sem resposta; undefined = não mostra. */
  firstResponseMinutes?: number | null;
  /** Prazo do protocolo aberto. */
  sla?: ConversationSla | null;
  /** Mostra o chip do responsável. */
  showOwner?: boolean;
  assigneeName?: string | null;
  hasAssignee?: boolean;
  /** Assumir uma conversa do assistente. Sem ele, o botão não aparece. */
  onTakeover?: () => void;
  modePending?: boolean;
  /** Sem ele, o botão Resolver não aparece (sem permissão ou já resolvida). */
  onResolve?: () => void;
  resolvePending?: boolean;
  /** Texto do prazo quando a conversa está adiada. */
  snoozedLabel?: string | null;
  /** Abre ou fecha a pesquisa nas mensagens. */
  onToggleSearch?: () => void;
  searchOpen?: boolean;
  /** Mostra ou recolhe o painel do contato. */
  onToggleContact?: () => void;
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
  agentName,
  firstResponseMinutes,
  sla,
  showOwner = false,
  assigneeName,
  hasAssignee = false,
  onTakeover,
  modePending = false,
  onResolve,
  resolvePending = false,
  snoozedLabel,
  onToggleSearch,
  onToggleContact,
  searchOpen = false,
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
    <div className="space-y-2 border-b px-3 py-2.5 sm:px-4">
      <div className="flex items-center gap-2">
        <div className="flex min-w-0 flex-1 items-center gap-1 sm:gap-3">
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
          <Avatar className="hidden h-10 w-10 shrink-0 sm:flex">
            {avatarUrl && <AvatarImage src={avatarUrl} alt="" />}
            <AvatarFallback className="bg-primary/10 text-sm font-semibold text-primary">
              {isGroup ? (
                <Users className="h-4 w-4" aria-label={t("conv.group")} />
              ) : (
                initials(title)
              )}
            </AvatarFallback>
          </Avatar>
          <div className="min-w-0">
            <p className="truncate font-semibold">{title}</p>
            <p className="truncate text-xs text-muted-foreground">{details.join(" · ")}</p>
          </div>
        </div>
        <div className="flex shrink-0 items-center gap-0.5 sm:gap-1">
          {onToggleSearch && (
            <Button
              type="button"
              variant="ghost"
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
          {onResolve && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="h-8 px-2"
              aria-label={t("conv.resolve")}
              title={t("conv.resolve")}
              disabled={resolvePending}
              onClick={onResolve}
            >
              {resolvePending ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <CheckCircle2 className="h-4 w-4" />
              )}
              <span className="hidden 2xl:inline">{t("conv.resolve")}</span>
            </Button>
          )}
          {actions}
          {onToggleContact && (
            <Button
              type="button"
              variant="ghost"
              size="icon"
              className="h-8 w-8"
              aria-label={t("panel.contactData")}
              title={t("panel.contactData")}
              onClick={onToggleContact}
            >
              <PanelRight className="h-4 w-4" />
            </Button>
          )}
        </div>
      </div>
      <div className="flex flex-wrap items-center gap-1.5">
        {queuePicker && (
          <QueueSelect
            queues={queues}
            value={queueId ?? ""}
            onChange={(id) => onMoveQueue(id || null)}
            ariaLabel={t("conv.sector")}
            className="h-7 text-xs"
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
        {!humanMode && (
          <Badge variant="outline" className="gap-1">
            <LionIcon className="h-3.5 w-3.5" />
            {agentLabel(agentName)}
          </Badge>
        )}
        {!humanMode && onTakeover && (
          <Button
            type="button"
            size="sm"
            className="ml-auto h-7 text-xs"
            disabled={modePending}
            onClick={onTakeover}
          >
            {modePending ? (
              <Loader2 className="h-3.5 w-3.5 animate-spin" />
            ) : (
              <UserCheck className="h-3.5 w-3.5" />
            )}
            {t("conv.takeover")}
          </Button>
        )}
      </div>
    </div>
  );
}
