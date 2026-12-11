"use client";

import { useState } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { useCreateTeamChat, useTeamPeople } from "../hooks/useTeamChat";
import { PeoplePicker } from "./PeoplePicker";

type Props = { onClose: () => void; onCreated: (chatId: string) => void };

/** Uma pessoa abre conversa direta; duas ou mais formam um grupo, que precisa de nome. */
export function NewTeamChatDialog({ onClose, onCreated }: Props) {
  const { data: people = [] } = useTeamPeople();
  const create = useCreateTeamChat();
  const [selected, setSelected] = useState<string[]>([]);
  const [name, setName] = useState("");
  const group = selected.length > 1;
  const ready = selected.length > 0 && (!group || !!name.trim());

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent aria-describedby={undefined}>
        <DialogHeader>
          <DialogTitle>{t("team.new")}</DialogTitle>
        </DialogHeader>
        <form
          className="space-y-4"
          onSubmit={(e) => {
            e.preventDefault();
            if (!ready) return;
            create.mutate(
              group
                ? { kind: "GROUP", name: name.trim(), userIds: selected }
                : { kind: "DIRECT", userIds: selected },
              { onSuccess: ({ id }) => onCreated(id) },
            );
          }}
        >
          <p className="text-sm text-muted-foreground">{t("team.newHint")}</p>
          <PeoplePicker people={people} selected={selected} onChange={setSelected} />
          {group && (
            <div className="space-y-2">
              <Label htmlFor="team-group-name">{t("team.groupName")}</Label>
              <Input
                id="team-group-name"
                maxLength={80}
                value={name}
                onChange={(e) => setName(e.target.value)}
              />
            </div>
          )}
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={onClose}>
              {t("common.cancel")}
            </Button>
            <Button type="submit" disabled={!ready || create.isPending}>
              {t(group ? "team.createGroup" : "team.openChat")}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
