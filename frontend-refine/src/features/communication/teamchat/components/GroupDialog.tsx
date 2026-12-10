"use client";

import { useState } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { PresenceDot } from "@/features/communication/omnichannel/components/PresenceDot";
import { useChangeGroup, useTeamPeople } from "../hooks/useTeamChat";
import type { TeamChat } from "../types/teamChat.types";
import { PeoplePicker } from "./PeoplePicker";

type Props = { chat: TeamChat; userId: string; onClose: () => void; onLeft: () => void };

/** Nome e pessoas do grupo. Monte só quando for abrir. */
export function GroupDialog({ chat, userId, onClose, onLeft }: Props) {
  const { data: people = [] } = useTeamPeople();
  const change = useChangeGroup(chat.id);
  const [name, setName] = useState(chat.name);
  const [adding, setAdding] = useState<string[]>([]);
  const outside = people.filter((p) => !chat.members.some((m) => m.id === p.id));

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent aria-describedby={undefined} className="max-h-[90dvh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>{t("team.group")}</DialogTitle>
        </DialogHeader>
        <form
          className="flex gap-2"
          onSubmit={(e) => {
            e.preventDefault();
            change.mutate({ type: "rename", name: name.trim() });
          }}
        >
          <Input
            aria-label={t("team.groupName")}
            maxLength={80}
            value={name}
            onChange={(e) => setName(e.target.value)}
          />
          <Button
            type="submit"
            variant="outline"
            disabled={!name.trim() || name.trim() === chat.name || change.isPending}
          >
            {t("common.save")}
          </Button>
        </form>
        <ul className="divide-y rounded-md border">
          {chat.members.map((member) => (
            <li key={member.id} className="flex items-center gap-2 px-3 py-2 text-sm">
              <PresenceDot presence={member.presence} />
              <span className="min-w-0 flex-1 truncate">
                {member.name}
                {member.id === userId && ` ${t("team.you")}`}
              </span>
              {chat.canRemove && member.id !== userId && (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  disabled={change.isPending}
                  aria-label={t("team.removePerson", { name: member.name })}
                  onClick={() => change.mutate({ type: "remove", userId: member.id })}
                >
                  {t("common.remove")}
                </Button>
              )}
            </li>
          ))}
        </ul>
        {outside.length > 0 && (
          <div className="space-y-2">
            <p className="text-sm font-medium">{t("team.addPeople")}</p>
            <PeoplePicker people={outside} selected={adding} onChange={setAdding} />
            <Button
              type="button"
              variant="outline"
              disabled={adding.length === 0 || change.isPending}
              onClick={() =>
                change.mutate({ type: "add", userIds: adding }, { onSuccess: () => setAdding([]) })
              }
            >
              {t("common.add")}
            </Button>
          </div>
        )}
        <Button
          type="button"
          variant="outline"
          className="text-destructive"
          disabled={change.isPending}
          onClick={() => change.mutate({ type: "remove", userId }, { onSuccess: onLeft })}
        >
          {t("team.leave")}
        </Button>
      </DialogContent>
    </Dialog>
  );
}
