"use client";

import { Fragment, useEffect, useRef, useState, type FormEvent } from "react";
import { ArrowLeft, Send, Trash2, UserPlus } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import {
  formatDaySeparator,
  formatMessageTime,
  messageDayKey,
} from "@/features/communication/omnichannel/utils/messageDates";
import {
  useDeleteTeamChat,
  useMarkTeamChatRead,
  useSendTeamMessage,
  useTeamMessages,
} from "../hooks/useTeamChat";
import type { TeamChat } from "../types/teamChat.types";
import { GroupDialog } from "./GroupDialog";

type Props = {
  chat: TeamChat;
  userId: string;
  connected: boolean;
  /** Também usado ao sair do grupo. */
  onBack: () => void;
};

/** Conversa aberta. Use key={chat.id}: o rascunho não passa de uma conversa para outra. */
export function TeamChatThread({ chat, userId, connected, onBack }: Props) {
  const {
    data: messages,
    isError,
    hasNextPage,
    fetchNextPage,
    isFetchingNextPage,
  } = useTeamMessages(chat.id, connected);
  const send = useSendTeamMessage(chat.id);
  const { mutate: markRead } = useMarkTeamChatRead(chat.id);
  const [body, setBody] = useState("");
  const [editing, setEditing] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const { can } = useAuthorization();
  const canDelete = can("team-chat:delete");
  const remove = useDeleteTeamChat(chat.id);
  const endRef = useRef<HTMLDivElement>(null);
  const lastSeq = messages?.at(-1)?.seq;

  // Mensagem nova aparece no fim; carregar as antigas não mexe na rolagem.
  useEffect(() => {
    endRef.current?.scrollIntoView?.({ block: "end" });
  }, [lastSeq]);

  // Só conta como lida com a aba do navegador à vista.
  const unread = chat.unread > 0;
  useEffect(() => {
    if (!unread || !lastSeq) return;
    const read = () => {
      if (document.visibilityState === "visible") markRead(lastSeq);
    };
    read();
    document.addEventListener("visibilitychange", read);
    return () => document.removeEventListener("visibilitychange", read);
  }, [unread, lastSeq, markRead]);

  const submit = (e?: FormEvent) => {
    e?.preventDefault();
    const text = body.trim();
    if (!text || send.isPending) return;
    send.mutate(text, { onSuccess: () => setBody("") });
  };

  return (
    <div className="flex h-full min-h-0 flex-col">
      <header className="flex items-center gap-2 border-b px-4 py-2">
        <Button
          type="button"
          variant="ghost"
          size="icon"
          className="md:hidden"
          aria-label={t("team.back")}
          onClick={onBack}
        >
          <ArrowLeft className="h-4 w-4" />
        </Button>
        <div className="min-w-0 flex-1">
          <h2 className="truncate text-sm font-semibold">{chat.name}</h2>
          {chat.kind === "GROUP" && (
            <p className="truncate text-xs text-muted-foreground">
              {chat.members.map((m) => m.name).join(", ")}
            </p>
          )}
        </div>
        {chat.kind === "GROUP" && (
          <Button type="button" variant="outline" size="sm" onClick={() => setEditing(true)}>
            <UserPlus className="h-4 w-4" />
            {t("team.group")}
          </Button>
        )}
        {canDelete && (
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="text-destructive"
            aria-label={t("team.delete")}
            title={t("team.delete")}
            onClick={() => setDeleting(true)}
          >
            <Trash2 className="h-4 w-4" />
          </Button>
        )}
      </header>
      <div className="min-h-0 flex-1 space-y-2 overflow-y-auto px-4 py-3" role="log">
        {hasNextPage && (
          <div className="text-center">
            <Button
              type="button"
              variant="ghost"
              size="sm"
              disabled={isFetchingNextPage}
              onClick={() => fetchNextPage()}
            >
              {t("team.older")}
            </Button>
          </div>
        )}
        {!messages && (
          <p className="text-sm text-muted-foreground">
            {t(isError ? "team.loadError" : "common.loading")}
          </p>
        )}
        {messages?.length === 0 && (
          <p className="py-10 text-center text-sm text-muted-foreground">{t("team.noMessages")}</p>
        )}
        {messages?.map((message, i) => {
          const mine = message.authorId === userId;
          const newDay =
            i === 0 ||
            messageDayKey(messages[i - 1].createdAt) !== messageDayKey(message.createdAt);
          return (
            <Fragment key={message.id}>
              {newDay && (
                <p className="py-2 text-center text-xs text-muted-foreground">
                  {formatDaySeparator(message.createdAt)}
                </p>
              )}
              <div className={cn("flex", mine && "justify-end")}>
                <div
                  className={cn(
                    "max-w-[80%] rounded-lg px-3 py-2 text-sm",
                    mine ? "bg-primary text-primary-foreground" : "bg-muted",
                  )}
                >
                  {!mine && chat.kind === "GROUP" && (
                    <p className="text-xs font-medium">{message.authorName}</p>
                  )}
                  <p className="whitespace-pre-wrap break-words">{message.body}</p>
                  <p className="text-right text-[10px] opacity-70">
                    {formatMessageTime(message.createdAt)}
                  </p>
                </div>
              </div>
            </Fragment>
          );
        })}
        <div ref={endRef} />
      </div>
      <form onSubmit={submit} className="flex items-end gap-2 border-t p-3">
        <Textarea
          rows={1}
          maxLength={4000}
          className="max-h-40 min-h-10 flex-1"
          aria-label={t("team.write")}
          placeholder={t("team.write")}
          value={body}
          onChange={(e) => setBody(e.target.value)}
          onKeyDown={(e) => {
            if (e.key !== "Enter" || e.shiftKey || e.nativeEvent.isComposing) return;
            e.preventDefault();
            submit();
          }}
        />
        <Button
          type="submit"
          size="icon"
          aria-label={t("conv.send")}
          disabled={!body.trim() || send.isPending}
        >
          <Send className="h-4 w-4" />
        </Button>
      </form>
      <ConfirmDialog
        open={deleting}
        onOpenChange={setDeleting}
        title={t("team.delete")}
        description={t("team.deleteConfirm", { name: chat.name })}
        confirmLabel={t("team.delete")}
        variant="destructive"
        isLoading={remove.isPending}
        onConfirm={() => remove.mutate(undefined, { onSuccess: onBack })}
      />
      {editing && (
        <GroupDialog
          chat={chat}
          userId={userId}
          onClose={() => setEditing(false)}
          onLeft={onBack}
        />
      )}
    </div>
  );
}
