"use client";

import { useState } from "react";
import { MessagesSquare, Plus } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { EmptyState } from "@/components/common/EmptyState";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { PauseButton } from "@/features/communication/omnichannel/components/inbox/PauseButton";
import { useOmnichannelPermissions } from "@/features/communication/omnichannel/hooks/useOmnichannel";
import { NewTeamChatDialog } from "@/features/communication/teamchat/components/NewTeamChatDialog";
import { TeamChatList } from "@/features/communication/teamchat/components/TeamChatList";
import { TeamChatThread } from "@/features/communication/teamchat/components/TeamChatThread";
import {
  useTeamChatRealtime,
  useTeamChats,
} from "@/features/communication/teamchat/hooks/useTeamChat";
import type { TeamChatFilter } from "@/features/communication/teamchat/types/teamChat.types";

const FILTERS: { value: TeamChatFilter; label: string }[] = [
  { value: "ALL", label: t("team.filter.all") },
  { value: "UNREAD", label: t("team.filter.unread") },
  { value: "GROUPS", label: t("team.filter.groups") },
];

export default function TeamChatPage() {
  const { user } = useAuth();
  const { can } = useAuthorization();
  const { canSend, canTakeover } = useOmnichannelPermissions();
  const allowed = can("team-chat:use");
  const connected = useTeamChatRealtime(allowed, user?.companyId);
  const { data: chats, isError } = useTeamChats(allowed, connected);
  const [filter, setFilter] = useState<TeamChatFilter>("ALL");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);

  if (!allowed) {
    return <p className="py-10 text-center text-sm text-muted-foreground">{t("team.denied")}</p>;
  }
  const userId = user?.id ?? "";
  const selected = chats?.find((c) => c.id === selectedId);
  // A conversa aberta continua na lista de não lidas enquanto está aberta.
  const shown = (chats ?? []).filter(
    (c) =>
      filter === "ALL" ||
      (filter === "GROUPS" ? c.kind === "GROUP" : c.unread > 0 || c.id === selectedId),
  );

  return (
    <Card className="h-[calc(100dvh-140px)] min-h-[480px] overflow-hidden">
      <div className="grid h-full grid-cols-1 md:grid-cols-[340px_minmax(0,1fr)]">
        <div className={cn("min-h-0 flex-col md:flex md:border-r", selected ? "hidden" : "flex")}>
          <div className="space-y-3 px-3 pb-2 pt-3">
            <div className="flex items-center justify-between gap-2">
              <h1 className="text-base font-semibold">{t("team.title")}</h1>
              <span className="flex items-center gap-1">
                {(canSend || canTakeover) && <PauseButton />}
                <Button type="button" size="sm" onClick={() => setCreating(true)}>
                  <Plus className="h-4 w-4" />
                  {t("team.new")}
                </Button>
              </span>
            </div>
            <Tabs value={filter} onValueChange={(value) => setFilter(value as TeamChatFilter)}>
              <TabsList className="w-full">
                {FILTERS.map(({ value, label }) => (
                  <TabsTrigger key={value} value={value} className="flex-1">
                    {label}
                  </TabsTrigger>
                ))}
              </TabsList>
            </Tabs>
          </div>
          <div className="min-h-0 flex-1 overflow-y-auto">
            {shown.length > 0 ? (
              <TeamChatList
                chats={shown}
                userId={userId}
                activeId={selectedId}
                onSelect={setSelectedId}
              />
            ) : (
              <p className="px-3 py-8 text-center text-sm text-muted-foreground">
                {t(chats ? "team.empty" : isError ? "team.loadError" : "common.loading")}
              </p>
            )}
          </div>
        </div>
        <div className={cn("min-h-0 md:block", selected ? "block" : "hidden")}>
          {selected ? (
            <TeamChatThread
              key={selected.id}
              chat={selected}
              userId={userId}
              connected={connected}
              onBack={() => setSelectedId(null)}
            />
          ) : (
            <EmptyState
              icon={<MessagesSquare className="h-8 w-8 text-muted-foreground" />}
              title={t("team.welcome")}
              description={t("team.welcomeText")}
            />
          )}
        </div>
      </div>
      {creating && (
        <NewTeamChatDialog
          onClose={() => setCreating(false)}
          onCreated={(id) => {
            setCreating(false);
            setFilter("ALL");
            setSelectedId(id);
          }}
        />
      )}
    </Card>
  );
}
