import { MoreVertical, type LucideIcon } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";

export type StatusMenuItem = {
  label: string;
  icon: LucideIcon;
  onSelect: () => void;
  disabled?: boolean;
  /** Por que está desligada, ou o que ela faz. */
  hint?: string;
};

/** Menu Opções: ações da conversa usadas de vez em quando. */
export function StatusMenu({ items }: { items: StatusMenuItem[] }) {
  if (items.length === 0) return null;
  return (
    // Sem modal: algumas opções abrem um diálogo, que precisa receber o foco.
    <DropdownMenu modal={false}>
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
        {items.map(({ label, icon: Icon, onSelect, disabled, hint }) => (
          <DropdownMenuItem key={label} onSelect={onSelect} disabled={disabled}>
            <Icon />
            <span>
              {label}
              {hint && <span className="block text-xs text-muted-foreground">{hint}</span>}
            </span>
          </DropdownMenuItem>
        ))}
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
