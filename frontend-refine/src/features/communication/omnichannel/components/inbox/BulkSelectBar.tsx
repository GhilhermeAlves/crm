import { useState } from "react";
import { X } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import type { BulkRequest, InboxAgent, InboxQueue } from "../../types/omnichannel.types";

type Props = {
  selected: string[];
  /** Total na tela, para o botão Selecionar todas. */
  total: number;
  onSelectAll: () => void;
  onClose: () => void;
  onRun: (request: BulkRequest) => void;
  pending: boolean;
  agents: InboxAgent[];
  queues: InboxQueue[];
  canAssign: boolean;
  canResolve: boolean;
};

const SELECT_CLASS = "h-8 w-full rounded-md border border-input bg-background px-2 text-xs";

/** Ações para as conversas marcadas. O valor do seletor codifica a ação e o destino. */
export function BulkSelectBar({
  selected,
  total,
  onSelectAll,
  onClose,
  onRun,
  pending,
  agents,
  queues,
  canAssign,
  canResolve,
}: Props) {
  const [choice, setChoice] = useState("");
  const run = () => {
    const [action, id] = choice.split(":") as [BulkRequest["action"], string | undefined];
    onRun({
      conversationIds: selected,
      action,
      ...(action === "ASSIGN" ? { userId: id } : {}),
      ...(action === "SECTOR" && id ? { queueId: id } : {}),
    });
    setChoice("");
  };

  return (
    <div className="space-y-2 border-b bg-muted/40 px-3 py-2">
      <div className="flex items-center justify-between gap-2 text-sm">
        <span role="status">{t("bulk.selected", { n: selected.length })}</span>
        <span className="flex items-center">
          <Button
            type="button"
            variant="ghost"
            size="sm"
            disabled={selected.length === total}
            onClick={onSelectAll}
          >
            {t("bulk.all")}
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="h-8 w-8"
            aria-label={t("bulk.close")}
            onClick={onClose}
          >
            <X className="h-4 w-4" />
          </Button>
        </span>
      </div>
      <div className="flex items-center gap-2">
        <select
          aria-label={t("bulk.action")}
          className={SELECT_CLASS}
          value={choice}
          onChange={(e) => setChoice(e.target.value)}
        >
          <option value="">{t("bulk.choose")}</option>
          <option value="READ">{t("bulk.read")}</option>
          <option value="UNREAD">{t("conv.status.unread")}</option>
          {canAssign && <option value="PENDING">{t("conv.status.pending")}</option>}
          {canAssign && <option value="UNASSIGN">{t("conv.transfer.remove")}</option>}
          {canResolve && <option value="RESOLVE">{t("conv.resolve")}</option>}
          {canAssign && agents.length > 0 && (
            <optgroup label={t("conv.transfer.to")}>
              {agents.map((a) => (
                <option key={a.id} value={`ASSIGN:${a.id}`}>
                  {a.name}
                </option>
              ))}
            </optgroup>
          )}
          {queues.length > 0 && (
            <optgroup label={t("bulk.sector")}>
              <option value="SECTOR:">{t("sector.default")}</option>
              {queues.map((q) => (
                <option key={q.id} value={`SECTOR:${q.id}`}>
                  {q.name}
                </option>
              ))}
            </optgroup>
          )}
        </select>
        <Button
          type="button"
          size="sm"
          disabled={!choice || selected.length === 0 || pending}
          onClick={run}
        >
          {t("bulk.apply")}
        </Button>
      </div>
    </div>
  );
}
