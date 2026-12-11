import { StickyNote, Trash2 } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import type { ConversationNote } from "../../types/omnichannel.types";
import { formatEventDate } from "../../utils/messageDates";

/** Anotação da equipe na linha do tempo, com cor própria para não parecer mensagem. */
export function NoteMarker({
  note,
  onDelete,
}: {
  note: ConversationNote;
  onDelete: (note: ConversationNote) => void;
}) {
  return (
    <div className="mx-auto my-2 max-w-[85%] rounded-lg border border-amber-300 bg-amber-50 px-3 py-2 text-sm text-amber-950 dark:border-amber-800 dark:bg-amber-950/40 dark:text-amber-100">
      <div className="flex items-center justify-between gap-2 text-[11px] font-medium">
        <span className="inline-flex items-center gap-1">
          <StickyNote className="h-3 w-3" aria-hidden />
          {t("note.by", { name: note.authorName || t("msgSearch.team") })} ·{" "}
          <time dateTime={note.createdAt}>{formatEventDate(note.createdAt)}</time>
        </span>
        {note.canDelete && (
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="h-6 w-6"
            aria-label={t("note.delete")}
            onClick={() => onDelete(note)}
          >
            <Trash2 className="h-3 w-3" />
          </Button>
        )}
      </div>
      <p className="whitespace-pre-wrap break-words">{note.body}</p>
    </div>
  );
}
