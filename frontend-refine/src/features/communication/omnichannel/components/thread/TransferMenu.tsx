import { useState } from "react";
import { Forward, Loader2, UserMinus } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { useInboxAgents } from "../../hooks/useOmnichannel";

type Props = {
  assigneeId: string | null;
  pending: boolean;
  onAssign: (userId: string) => void;
  onUnassign: () => void;
};

const normalize = (value: string) =>
  value
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase();

/** Encaminhar a conversa para outra pessoa da equipe ou tirar o responsável. */
export function TransferMenu({ assigneeId, pending, onAssign, onUnassign }: Props) {
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState("");
  const agents = useInboxAgents(open);
  const options = (agents.data ?? []).filter(
    (a) => a.id !== assigneeId && normalize(a.name).includes(normalize(query.trim())),
  );
  const run = (action: () => void) => {
    setOpen(false);
    setQuery("");
    action();
  };

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger asChild>
        <Button
          type="button"
          variant="outline"
          size="icon"
          className="h-8 w-8"
          aria-label={t("conv.transfer")}
          title={t("conv.transfer")}
          disabled={pending}
        >
          {pending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Forward className="h-4 w-4" />}
        </Button>
      </PopoverTrigger>
      <PopoverContent align="end" className="w-64 p-2">
        <Input
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder={t("conv.transfer.to")}
          aria-label={t("conv.transfer.to")}
          className="h-8"
        />
        <ul className="mt-2 max-h-56 overflow-y-auto">
          {options.map((agent) => (
            <li key={agent.id}>
              <button
                type="button"
                className="w-full truncate rounded-sm px-2 py-1.5 text-left text-sm hover:bg-accent focus-visible:bg-accent focus-visible:outline-none"
                onClick={() => run(() => onAssign(agent.id))}
              >
                {agent.name}
              </button>
            </li>
          ))}
        </ul>
        {options.length === 0 && (
          <p className="px-2 py-1.5 text-sm text-muted-foreground">
            {agents.isError
              ? t("conv.transfer.error")
              : agents.isLoading
                ? t("common.loading")
                : t("conv.transfer.none")}
          </p>
        )}
        {assigneeId && (
          <Button
            type="button"
            variant="ghost"
            size="sm"
            className="mt-1 w-full justify-start border-t"
            onClick={() => run(onUnassign)}
          >
            <UserMinus className="h-4 w-4" />
            {t("conv.transfer.remove")}
          </Button>
        )}
      </PopoverContent>
    </Popover>
  );
}
