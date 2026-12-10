"use client";

import { useState, type FormEvent } from "react";
import { Pencil, Plus, Trash2, Zap } from "lucide-react";
import { t } from "@/i18n";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { useChangeQuickReply, useQuickReplies } from "../hooks/useOmnichannel";
import type { QuickReply } from "../types/omnichannel.types";

type Draft = { id?: string; shortcut: string; body: string };

/** Atalhos usados com "/" no campo de mensagem. */
export function QuickRepliesCard({ canEdit }: { canEdit: boolean }) {
  const { data: replies = [], isLoading, isError } = useQuickReplies();
  const change = useChangeQuickReply();
  const [draft, setDraft] = useState<Draft | null>(null);
  const [toDelete, setToDelete] = useState<QuickReply | null>(null);

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!draft?.shortcut.trim() || !draft.body.trim()) return;
    change.mutate(
      {
        type: "save",
        id: draft.id,
        request: { shortcut: draft.shortcut.trim(), body: draft.body.trim() },
      },
      { onSuccess: () => setDraft(null) },
    );
  };

  return (
    <Card>
      <CardHeader className="flex flex-row items-start justify-between gap-2 space-y-0">
        <div className="space-y-1.5">
          <CardTitle className="flex items-center gap-2 text-base">
            <Zap className="h-4 w-4" />
            {t("quick.title")}
          </CardTitle>
          <p className="text-sm text-muted-foreground">{t("quick.text")}</p>
        </div>
        {canEdit && (
          <Button size="sm" onClick={() => setDraft({ shortcut: "", body: "" })}>
            <Plus className="h-4 w-4" />
            {t("quick.new")}
          </Button>
        )}
      </CardHeader>
      <CardContent>
        {isLoading || isError || replies.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            {t(isLoading ? "common.loading" : isError ? "quick.error" : "quick.empty")}
          </p>
        ) : (
          <ul className="divide-y rounded-md border">
            {replies.map((r) => (
              <li key={r.id} className="flex items-center justify-between gap-2 px-3 py-2">
                <div className="min-w-0 text-sm">
                  <p className="font-medium">/{r.shortcut}</p>
                  <p className="truncate text-muted-foreground">{r.body}</p>
                </div>
                {canEdit && (
                  <div className="flex shrink-0 gap-1">
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8"
                      aria-label={t("quick.edit", { name: r.shortcut })}
                      onClick={() => setDraft(r)}
                    >
                      <Pencil className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8 hover:text-destructive"
                      aria-label={t("quick.remove", { name: r.shortcut })}
                      onClick={() => setToDelete(r)}
                    >
                      <Trash2 className="h-4 w-4" />
                    </Button>
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}
      </CardContent>

      <Dialog open={draft !== null} onOpenChange={(open) => !open && setDraft(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{draft?.id ? t("quick.editTitle") : t("quick.new")}</DialogTitle>
          </DialogHeader>
          {draft && (
            <form onSubmit={handleSubmit} className="space-y-4">
              <div className="space-y-1.5">
                <Label htmlFor="quick-shortcut">{t("quick.shortcut")}</Label>
                <Input
                  id="quick-shortcut"
                  value={draft.shortcut}
                  maxLength={31}
                  placeholder={t("quick.shortcutHint")}
                  onChange={(e) => setDraft({ ...draft, shortcut: e.target.value })}
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="quick-body">{t("quick.body")}</Label>
                <Textarea
                  id="quick-body"
                  value={draft.body}
                  maxLength={2000}
                  rows={5}
                  onChange={(e) => setDraft({ ...draft, body: e.target.value })}
                />
                <p className="text-xs text-muted-foreground">{t("quick.variables")}</p>
              </div>
              <div className="flex justify-end gap-2">
                <Button type="button" variant="outline" onClick={() => setDraft(null)}>
                  {t("common.cancel")}
                </Button>
                <Button
                  type="submit"
                  disabled={!draft.shortcut.trim() || !draft.body.trim() || change.isPending}
                >
                  {t("common.save")}
                </Button>
              </div>
            </form>
          )}
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={toDelete !== null}
        onOpenChange={(open) => !open && setToDelete(null)}
        title={t("quick.removeTitle")}
        description={t("quick.removeText", { name: toDelete?.shortcut ?? "" })}
        confirmLabel={t("common.remove")}
        variant="destructive"
        onConfirm={() =>
          toDelete &&
          change.mutate({ type: "delete", id: toDelete.id }, { onSuccess: () => setToDelete(null) })
        }
        isLoading={change.isPending}
      />
    </Card>
  );
}
