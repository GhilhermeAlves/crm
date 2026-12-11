"use client";

import { useState } from "react";
import { Plus, X } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useContactProfile, useContactTags, useSetContactTags } from "../hooks/useContacts";

const MAX_LENGTH = 40;

/** Etiquetas do cliente; escrever um nome novo cria a etiqueta. */
export function ContactTags({ companyId, contactId }: { companyId: string; contactId: string }) {
  const { can } = useAuthorization();
  const canEdit = can("contact:update");
  const profile = useContactProfile(companyId, contactId);
  const { data: known = [] } = useContactTags(canEdit ? companyId : null);
  const save = useSetContactTags(companyId, contactId);
  const [name, setName] = useState("");

  if (!profile.data) return null;
  const names = profile.data.tags.map((tag) => tag.name);
  const listId = `tags-${contactId}`;

  const add = () => {
    const value = name.trim();
    if (!value) return;
    if (names.some((n) => n.toLowerCase() === value.toLowerCase())) {
      setName("");
      return;
    }
    save.mutate([...names, value], { onSuccess: () => setName("") });
  };

  return (
    <section aria-label={t("profile.tags")} className="space-y-2">
      <h3 className="text-sm font-semibold">{t("profile.tags")}</h3>
      {names.length === 0 ? (
        <p className="text-sm text-muted-foreground">{t("profile.tags.empty")}</p>
      ) : (
        <ul className="flex flex-wrap gap-1.5">
          {names.map((tag) => (
            <li
              key={tag}
              className="inline-flex max-w-full items-center gap-1 rounded-full bg-muted px-2 py-0.5 text-xs font-medium"
            >
              <span className="truncate">{tag}</span>
              {canEdit && (
                <button
                  type="button"
                  className="rounded-full p-0.5 text-muted-foreground hover:text-foreground"
                  aria-label={t("profile.tags.remove", { name: tag })}
                  disabled={save.isPending}
                  onClick={() => save.mutate(names.filter((n) => n !== tag))}
                >
                  <X className="h-3 w-3" />
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
      {canEdit && (
        <form
          className="flex gap-2"
          onSubmit={(e) => {
            e.preventDefault();
            add();
          }}
        >
          <Input
            list={listId}
            className="h-8"
            maxLength={MAX_LENGTH}
            aria-label={t("profile.tags.new")}
            placeholder={t("profile.tags.new")}
            value={name}
            onChange={(e) => setName(e.target.value)}
          />
          <datalist id={listId}>
            {known
              .filter((tag) => !names.includes(tag.name))
              .map((tag) => (
                <option key={tag.id} value={tag.name} />
              ))}
          </datalist>
          <Button
            type="submit"
            variant="outline"
            size="icon"
            className="h-8 w-8 shrink-0"
            aria-label={t("profile.tags.add")}
            disabled={!name.trim() || save.isPending}
          >
            <Plus className="h-4 w-4" />
          </Button>
        </form>
      )}
    </section>
  );
}
