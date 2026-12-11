"use client";

import { Coffee, Play } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { usePresence, useSetPaused } from "../../hooks/useMonitor";

/** Mantém a pessoa conectada no painel ao vivo e deixa avisar que está em pausa. */
export function PauseButton() {
  const { data } = usePresence();
  const setPaused = useSetPaused();
  if (!data) return null;
  const Icon = data.paused ? Play : Coffee;
  return (
    <Button
      type="button"
      size="sm"
      variant={data.paused ? "default" : "ghost"}
      className="h-8 gap-1.5 px-2 text-xs"
      disabled={setPaused.isPending}
      onClick={() => setPaused.mutate(!data.paused)}
      title={t("live.pauseHint")}
    >
      <Icon className="h-3.5 w-3.5" aria-hidden />
      {data.paused ? t("live.resume") : t("live.pause")}
    </Button>
  );
}
