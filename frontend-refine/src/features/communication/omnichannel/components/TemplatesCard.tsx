"use client";

import { useEffect } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { FileCheck2, Loader2, RefreshCw } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import {
  useApprovedTemplates,
  useRequestTemplateSync,
  useTemplateSync,
} from "../hooks/useTemplates";
import type { Channel } from "../types/omnichannel.types";
import { parseServerDate } from "../utils/messageDates";

function ChannelTemplates({ channel, canEdit }: { channel: Channel; canEdit: boolean }) {
  const queryClient = useQueryClient();
  const { data: templates = [] } = useApprovedTemplates(channel.id);
  const { data: sync } = useTemplateSync(channel.id);
  const request = useRequestTemplateSync(channel.id);
  const running = request.isPending || sync?.state === "REQUESTED";
  const finishedAt = sync?.finishedAt;
  // Terminou a atualização: a lista mostrada precisa ser a nova.
  useEffect(() => {
    if (finishedAt) {
      queryClient.invalidateQueries({
        queryKey: ["omnichannel", "templates", channel.id, "approved"],
      });
    }
  }, [finishedAt, channel.id, queryClient]);

  return (
    <div className="space-y-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <p className="font-medium">{channel.name}</p>
          <p role="status" className="text-xs text-muted-foreground">
            {running
              ? t("template.syncing")
              : finishedAt
                ? t("template.syncedAt", {
                    n: templates.length,
                    time: parseServerDate(finishedAt).toLocaleString("pt-BR", {
                      dateStyle: "short",
                      timeStyle: "short",
                    }),
                  })
                : t("template.neverSynced")}
          </p>
        </div>
        {canEdit && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={running}
            onClick={() => request.mutate()}
          >
            {running ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <RefreshCw className="h-4 w-4" />
            )}
            {t("template.sync")}
          </Button>
        )}
      </div>
      {!running && sync?.error && <p className="text-sm text-destructive">{sync.error}</p>}
      {templates.length > 0 && (
        <ul className="divide-y rounded-md border">
          {templates.map((item) => (
            <li key={item.id} className="px-3 py-2 text-sm">
              <span className="font-medium">{item.name}</span>{" "}
              <span className="text-xs text-muted-foreground">{item.language}</span>
              <span className="block truncate text-muted-foreground">{item.body}</span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** Modelos aprovados dos canais oficiais. Sem canal oficial, o cartão não aparece. */
export function TemplatesCard({ channels, canEdit }: { channels: Channel[]; canEdit: boolean }) {
  const official = channels.filter((c) => c.provider === "META_CLOUD");
  if (official.length === 0) return null;
  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2 text-base">
          <FileCheck2 className="h-4 w-4" />
          {t("template.title")}
        </CardTitle>
        <p className="text-sm text-muted-foreground">{t("template.text")}</p>
      </CardHeader>
      <CardContent className="space-y-6">
        {official.map((channel) => (
          <ChannelTemplates key={channel.id} channel={channel} canEdit={canEdit} />
        ))}
      </CardContent>
    </Card>
  );
}
