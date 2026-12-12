import Link from "next/link";
import { Unplug } from "lucide-react";
import { t } from "@/i18n";
import { ROUTES } from "@/lib/constants";
import { Button } from "@/components/ui/button";

/** Canal apagado ou desconectado: avisa antes que alguém tente responder. */
export function ChannelNotice({ problem }: { problem: "removed" | "inactive" }) {
  return (
    <div
      role="status"
      className="mx-2 mb-2 flex flex-wrap items-center gap-2 rounded-xl border border-destructive/30 bg-destructive/5 px-3 py-2 text-sm sm:mx-3"
    >
      <Unplug className="h-4 w-4 shrink-0 text-destructive" aria-hidden />
      <span className="min-w-0 flex-1">{t(`channel.problem.${problem}`)}</span>
      <Button asChild variant="outline" size="sm" className="h-7">
        <Link href={ROUTES.CHANNELS}>{t("channel.problem.action")}</Link>
      </Button>
    </div>
  );
}
