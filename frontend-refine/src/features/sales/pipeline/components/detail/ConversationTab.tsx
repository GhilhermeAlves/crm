"use client";

import Link from "next/link";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useConversation } from "@/features/communication/omnichannel/hooks/useOmnichannel";
import { byTime } from "@/features/communication/omnichannel/utils/timeline";

const dateTime = new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short" });

/** Últimas mensagens, só para leitura. Para responder, abre o Atendimento. */
export function ConversationTab({ conversationId }: { conversationId: string | null }) {
  const { data, isError } = useConversation(conversationId);
  if (!conversationId) {
    return <p className="text-sm text-muted-foreground">{t("funnel.detail.noConversation")}</p>;
  }
  if (isError) {
    return (
      <p role="alert" className="text-sm text-muted-foreground">
        {t("funnel.detail.conversationError")}
      </p>
    );
  }
  if (!data) return <Skeleton className="h-40 w-full" />;
  return (
    <div className="space-y-3">
      <Button asChild variant="outline" size="sm">
        <Link href={`/inbox?conversation=${conversationId}`}>
          {t("funnel.detail.openConversation")}
        </Link>
      </Button>
      <ol className="max-h-96 space-y-2 overflow-y-auto">
        {byTime(data.messages.content).map((message) => (
          <li
            key={message.id}
            className={cn(
              "w-fit max-w-[85%] rounded-md px-3 py-2 text-sm",
              message.direction === "OUTBOUND" ? "ml-auto bg-primary/10" : "bg-muted",
            )}
          >
            <p className="whitespace-pre-wrap break-words">{message.body}</p>
            <p className="text-xs text-muted-foreground">
              {message.senderName && `${message.senderName} · `}
              {dateTime.format(new Date(message.createdAt))}
            </p>
          </li>
        ))}
      </ol>
    </div>
  );
}
