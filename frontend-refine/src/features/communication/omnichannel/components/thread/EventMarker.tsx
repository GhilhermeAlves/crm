import type { ConversationEvent } from "../../types/omnichannel.types";
import { formatEventDate } from "../../utils/messageDates";
import { eventText } from "../../utils/timeline";

/** Marco na linha do tempo: "Ana aceitou a conversa · 10/12/2026, 14:05". */
export function EventMarker({ event }: { event: ConversationEvent }) {
  return (
    <p className="py-1 text-center text-[11px] text-muted-foreground">
      {eventText(event)} ·{" "}
      <time dateTime={event.createdAt}>{formatEventDate(event.createdAt)}</time>
    </p>
  );
}
