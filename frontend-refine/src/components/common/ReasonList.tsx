"use client";

import { useState, type FormEvent } from "react";
import { Check, Pencil, Plus, Trash2, X } from "lucide-react";
import { t } from "@/i18n";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

export type Reason = { id: string; name: string };

export type ReasonChange =
  | { type: "create"; name: string }
  | { type: "rename"; id: string; name: string }
  | { type: "delete"; id: string };

type Props = {
  reasons: Reason[];
  isLoading: boolean;
  isError: boolean;
  canEdit: boolean;
  change: {
    isPending: boolean;
    mutate: (change: ReasonChange, options?: { onSuccess?: () => void }) => void;
  };
  /** Aviso ao remover. */
  removeText: (name: string) => string;
};

/** Lista de motivos com inclusão, troca de nome e remoção. */
export function ReasonList({ reasons, isLoading, isError, canEdit, change, removeText }: Props) {
  const [name, setName] = useState("");
  const [editing, setEditing] = useState<Reason | null>(null);
  const [toDelete, setToDelete] = useState<Reason | null>(null);

  const handleAdd = (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    change.mutate({ type: "create", name: name.trim() }, { onSuccess: () => setName("") });
  };

  const handleRename = (e: FormEvent) => {
    e.preventDefault();
    if (!editing?.name.trim()) return;
    change.mutate(
      { type: "rename", id: editing.id, name: editing.name.trim() },
      { onSuccess: () => setEditing(null) },
    );
  };

  return (
    <div className="space-y-3">
      {isLoading || isError || reasons.length === 0 ? (
        <p className="text-sm text-muted-foreground">
          {t(isLoading ? "common.loading" : isError ? "reason.error" : "reason.none")}
        </p>
      ) : (
        <ul className="divide-y rounded-md border">
          {reasons.map((r) => (
            <li key={r.id} className="flex items-center justify-between gap-2 px-3 py-2">
              {editing?.id === r.id ? (
                <form onSubmit={handleRename} className="flex flex-1 items-center gap-2">
                  <Input
                    value={editing.name}
                    onChange={(e) => setEditing({ id: r.id, name: e.target.value })}
                    aria-label={t("reason.editName")}
                    maxLength={80}
                    className="h-8"
                    autoFocus
                  />
                  <Button
                    type="submit"
                    size="icon"
                    className="h-8 w-8"
                    disabled={change.isPending}
                    aria-label={t("common.save")}
                  >
                    <Check className="h-4 w-4" />
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon"
                    className="h-8 w-8"
                    aria-label={t("common.cancel")}
                    onClick={() => setEditing(null)}
                  >
                    <X className="h-4 w-4" />
                  </Button>
                </form>
              ) : (
                <>
                  <p className="min-w-0 truncate text-sm font-medium">{r.name}</p>
                  {canEdit && (
                    <div className="flex shrink-0 gap-1">
                      <Button
                        variant="ghost"
                        size="icon"
                        className="h-8 w-8"
                        aria-label={t("reason.rename", { name: r.name })}
                        onClick={() => setEditing(r)}
                      >
                        <Pencil className="h-4 w-4" />
                      </Button>
                      <Button
                        variant="ghost"
                        size="icon"
                        className="h-8 w-8 hover:text-destructive"
                        aria-label={t("reason.remove", { name: r.name })}
                        onClick={() => setToDelete(r)}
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
            placeholder={t("reason.newName")}
            aria-label={t("reason.newName")}
            maxLength={80}
          />
          <Button type="submit" disabled={!name.trim() || change.isPending}>
            <Plus className="h-4 w-4" />
            {t("common.add")}
          </Button>
        </form>
      )}
      <ConfirmDialog
        open={toDelete !== null}
        onOpenChange={(open) => !open && setToDelete(null)}
        title={t("reason.removeTitle")}
        description={removeText(toDelete?.name ?? "")}
        confirmLabel={t("common.remove")}
        variant="destructive"
        onConfirm={() =>
          toDelete &&
          change.mutate({ type: "delete", id: toDelete.id }, { onSuccess: () => setToDelete(null) })
        }
        isLoading={change.isPending}
      />
    </div>
  );
}
