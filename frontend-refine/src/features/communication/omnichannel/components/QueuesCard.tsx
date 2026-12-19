"use client";

import { t } from "@/i18n";
import { useState, type FormEvent } from "react";
import { Check, Layers, Pencil, Plus, Trash2, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { useCreateQueue, useDeleteQueue, useQueues, useRenameQueue } from "../hooks/useOmnichannel";
import type { InboxQueue } from "../types/omnichannel.types";

/** Filas (setores) do Inbox: as conversas sem fila ficam em "Geral". */
export function QueuesCard({ canEdit }: { canEdit: boolean }) {
  const { data: queues = [], isLoading } = useQueues();
  const createQueue = useCreateQueue();
  const renameQueue = useRenameQueue();
  const deleteQueue = useDeleteQueue();
  const [name, setName] = useState("");
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editName, setEditName] = useState("");
  const [toDelete, setToDelete] = useState<InboxQueue | null>(null);

  const handleAdd = (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    createQueue.mutate(name.trim(), { onSuccess: () => setName("") });
  };

  const handleRename = (e: FormEvent) => {
    e.preventDefault();
    if (!editingId || !editName.trim()) return;
    renameQueue.mutate(
      { id: editingId, name: editName.trim() },
      { onSuccess: () => setEditingId(null) },
    );
  };

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2 text-base">
          <Layers className="h-4 w-4" />
          {t("sector.title")}
        </CardTitle>
        <p className="text-sm text-muted-foreground">{t("sector.text")}</p>
      </CardHeader>
      <CardContent className="space-y-3">
        {isLoading ? (
          <p className="text-sm text-muted-foreground">{t("common.loading")}</p>
        ) : queues.length === 0 ? (
          <p className="text-sm text-muted-foreground">{t("sector.none")}</p>
        ) : (
          <ul className="divide-y rounded-md border">
            {queues.map((q) => (
              <li key={q.id} className="flex items-center justify-between gap-2 px-3 py-2">
                {editingId === q.id ? (
                  <form onSubmit={handleRename} className="flex flex-1 items-center gap-2">
                    <Input
                      value={editName}
                      onChange={(e) => setEditName(e.target.value)}
                      aria-label={t("sector.editName")}
                      maxLength={80}
                      className="h-8"
                      autoFocus
                    />
                    <Button
                      type="submit"
                      size="icon"
                      className="h-8 w-8"
                      aria-label={t("common.save")}
                      disabled={renameQueue.isPending}
                    >
                      <Check className="h-4 w-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8"
                      aria-label={t("common.cancel")}
                      onClick={() => setEditingId(null)}
                    >
                      <X className="h-4 w-4" />
                    </Button>
                  </form>
                ) : (
                  <>
                    <div className="min-w-0">
                      <p className="truncate text-sm font-medium">{q.name}</p>
                      <p className="text-xs text-muted-foreground">
                        {t("sector.open", { n: q.openConversations })}
                      </p>
                    </div>
                    {canEdit && (
                      <div className="flex shrink-0 gap-1">
                        <Button
                          variant="ghost"
                          size="icon"
                          className="h-8 w-8"
                          aria-label={t("sector.rename", { name: q.name })}
                          onClick={() => {
                            setEditingId(q.id);
                            setEditName(q.name);
                          }}
                        >
                          <Pencil className="h-4 w-4" />
                        </Button>
                        <Button
                          variant="ghost"
                          size="icon"
                          className="h-8 w-8 hover:text-destructive"
                          aria-label={t("sector.remove", { name: q.name })}
                          onClick={() => setToDelete(q)}
                        >
                          <Trash2 className="h-4 w-4" />
                        </Button>
                      </div>
                    )}
                  </>
                )}
              </li>
            ))}
          </ul>
        )}

        {canEdit && (
          <form onSubmit={handleAdd} className="flex items-center gap-2">
            <Input
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={t("sector.newExample")}
              aria-label={t("sector.newName")}
              maxLength={80}
            />
            <Button type="submit" disabled={!name.trim() || createQueue.isPending}>
              <Plus className="h-4 w-4" />
              {t("common.add")}
            </Button>
          </form>
        )}
      </CardContent>

      <ConfirmDialog
        open={toDelete !== null}
        onOpenChange={(open) => !open && setToDelete(null)}
        title={t("sector.removeTitle")}
        description={t("sector.removeText", { name: toDelete?.name ?? "" })}
        confirmLabel={t("common.remove")}
        variant="destructive"
        onConfirm={() =>
          toDelete && deleteQueue.mutate(toDelete.id, { onSuccess: () => setToDelete(null) })
        }
        isLoading={deleteQueue.isPending}
      />
    </Card>
  );
}
