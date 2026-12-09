import { cn } from "@/lib/utils";
import type { InboxQueue } from "../../types/omnichannel.types";
import { DEFAULT_QUEUE_NAME } from "../../utils/inbox";

type Props = {
  queues: InboxQueue[];
  /** Fila escolhida; "" = sem escolha (todas no filtro, Geral na conversa). */
  value: string;
  onChange: (queueId: string) => void;
  /** Texto da opção vazia. */
  emptyLabel?: string;
  ariaLabel: string;
  disabled?: boolean;
  className?: string;
};

/** Seletor compacto de fila (filtro da lista e fila da conversa). */
export function QueueSelect({
  queues,
  value,
  onChange,
  emptyLabel = DEFAULT_QUEUE_NAME,
  ariaLabel,
  disabled,
  className,
}: Props) {
  return (
    <select
      aria-label={ariaLabel}
      value={value}
      disabled={disabled}
      onChange={(e) => onChange(e.target.value)}
      className={cn(
        "h-9 rounded-md border border-input bg-background px-2 text-sm ring-offset-background focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:opacity-50",
        className,
      )}
    >
      <option value="">{emptyLabel}</option>
      {queues.map((q) => (
        <option key={q.id} value={q.id}>
          {q.name}
        </option>
      ))}
    </select>
  );
}
