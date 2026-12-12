"use client";

import { useState } from "react";
import Link from "next/link";
import { useQueryClient } from "@tanstack/react-query";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { ChatThread } from "@/features/communication/omnichannel/components/ChatThread";
import {
  useChannels,
  useConversation,
  useOmnichannelPermissions,
  useSendMessage,
} from "@/features/communication/omnichannel/hooks/useOmnichannel";
import { StartConversationDialog } from "@/features/communication/omnichannel/components/inbox/StartConversationDialog";

/** A conversa do contato dentro do negócio: responde, resolve e usa as opções do Atendimento. */
export function DealConversation({
  conversationId,
  contactId,
}: {
  conversationId: string | null;
  contactId: string;
}) {
  const queryClient = useQueryClient();
  const [starting, setStarting] = useState(false);
  const conversation = useConversation(conversationId);
  const channels = useChannels();
  const send = useSendMessage();
  const { canSend } = useOmnichannelPermissions();

  if (!conversationId) {
    return (
      <div className="space-y-3">
        <p className="text-sm text-muted-foreground">{t("funnel.detail.noConversation")}</p>
        {canSend && (
          <Button size="sm" onClick={() => setStarting(true)}>
            {t("funnel.detail.startConversation")}
          </Button>
        )}
        {starting && (
          <StartConversationDialog
            channels={channels.data ?? []}
            initialContactId={contactId}
            onClose={() => setStarting(false)}
            onStarted={() => {
              setStarting(false);
              // A ficha recarrega e passa a mostrar a conversa nova.
              void queryClient.invalidateQueries({ queryKey: ["opportunities"] });
            }}
          />
        )}
      </div>
    );
  }
  if (conversation.isError) {
    return (
      <p role="alert" className="text-sm text-muted-foreground">
        {t("funnel.detail.conversationError")}
      </p>
    );
  }
  const channel = conversation.data
    ? channels.data?.find((ch) => ch.id === conversation.data!.channelId)
    : undefined;
  const channelProblem =
    !conversation.data || !channels.isSuccess
      ? null
      : !channel
        ? ("removed" as const)
        : channel.status !== "ACTIVE"
          ? ("inactive" as const)
          : null;

  return (
    <div className="space-y-2">
      <div className="flex justify-end">
        <Button asChild variant="link" size="sm" className="h-auto p-0">
          <Link href={`/inbox?conversation=${conversationId}`}>
            {t("funnel.detail.openConversation")}
          </Link>
        </Button>
      </div>
      <div className="flex h-[60vh] min-h-[360px] flex-col overflow-hidden rounded-lg border">
        <ChatThread
          detail={conversation.data}
          isLoading={conversation.isLoading}
          canSend={canSend && !channelProblem}
          channelProblem={channelProblem}
          channelName={channel?.name ?? null}
          sending={send.isPending}
          onSend={(body) => send.mutate({ conversationId, body })}
        />
      </div>
    </div>
  );
}
