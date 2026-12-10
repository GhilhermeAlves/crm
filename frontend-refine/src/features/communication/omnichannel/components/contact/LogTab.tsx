import { t } from "@/i18n";
import { useConversationEvents } from "../../hooks/useOmnichannel";
import { formatEventDate } from "../../utils/messageDates";
import { byTime, eventText } from "../../utils/timeline";
import { PanelState } from "./PanelState";

/** Registro de ações da conversa, da mais nova para a mais antiga. */
export function LogTab({ conversationId }: { conversationId: string }) {
  const events = useConversationEvents(conversationId);
  const items = byTime(events.data ?? []).reverse();
  return (
    <PanelState query={events}>
      {items.length === 0 ? (
        <p className="text-center text-sm text-muted-foreground">{t("panel.log.empty")}</p>
      ) : (
        <ol className="space-y-3 text-sm">
          {items.map((event) => (
            <li key={event.id}>
              <p className="break-words">{eventText(event)}</p>
              <time dateTime={event.createdAt} className="text-xs text-muted-foreground">
                {formatEventDate(event.createdAt)}
              </time>
            </li>
          ))}
        </ol>
      )}
    </PanelState>
  );
}
