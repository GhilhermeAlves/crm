import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import type { PresenceState } from "../types/omnichannel.types";

const PRESENCE: Record<PresenceState, { label: string; dot: string }> = {
  ONLINE: { label: t("live.presence.online"), dot: "bg-emerald-500" },
  PAUSED: { label: t("live.presence.paused"), dot: "bg-orange-400" },
  OFFLINE: { label: t("live.presence.offline"), dot: "bg-muted-foreground/40" },
};

/** Bolinha com a situação da pessoa: conectada, em pausa ou desconectada. */
export function PresenceDot({ presence }: { presence: PresenceState }) {
  const { label, dot } = PRESENCE[presence];
  return (
    <span
      className={cn("h-2 w-2 shrink-0 rounded-full", dot)}
      role="img"
      aria-label={label}
      title={label}
    />
  );
}
