import { MailOpen, MoreVertical, Undo2 } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";

type Props = {
  /** Sem a função, a opção não aparece. */
  onMarkUnread?: () => void;
  onSetPending?: () => void;
};

/** Menu Opções: mudanças menos usadas da conversa. */
export function StatusMenu({ onMarkUnread, onSetPending }: Props) {
  if (!onMarkUnread && !onSetPending) return null;
  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button
          type="button"
          variant="outline"
          size="icon"
          className="h-8 w-8"
          aria-label={t("conv.options")}
          title={t("conv.options")}
        >
          <MoreVertical className="h-4 w-4" />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end">
        {onMarkUnread && (
          <DropdownMenuItem onSelect={onMarkUnread}>
            <MailOpen />
            {t("conv.status.unread")}
          </DropdownMenuItem>
        )}
        {onSetPending && (
          <DropdownMenuItem onSelect={onSetPending}>
            <Undo2 />
            {t("conv.status.pending")}
          </DropdownMenuItem>
        )}
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
