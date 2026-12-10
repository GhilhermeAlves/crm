import { useRef, useState, type FormEvent, type KeyboardEvent } from "react";
import { CalendarClock, Loader2, Send, Sparkles, StickyNote, Zap } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { useAiPermissions, useSuggestReply } from "@/features/automation/ai/hooks/useAi";
import { useChangeNote, useQuickReplies } from "../../hooks/useOmnichannel";
import type { QuickReply } from "../../types/omnichannel.types";
import { fillVariables, matchQuickReplies } from "../../utils/quickReplies";

type Props = {
  conversationId: string;
  /** Dados do cliente para as variáveis dos atalhos. */
  customer: { name: string; phone: string };
  canSend: boolean;
  canNote: boolean;
  sending: boolean;
  onSend: (body: string) => void;
  /** Sem ele, o botão Programar envio não aparece. */
  onSchedule?: (body: string, onSaved: () => void) => void;
};

const NOTE_MAX = 2000;
const MESSAGE_MAX = 4096;

/**
 * Campo de mensagem. Enter envia e Shift+Enter quebra a linha; "/" abre os atalhos.
 * No modo anotação o texto só vai para a equipe. Use key={conversationId}: assim o
 * rascunho de um cliente não aparece na conversa de outro.
 */
export function Composer({
  conversationId,
  customer,
  canSend,
  canNote,
  sending,
  onSend,
  onSchedule,
}: Props) {
  const [body, setBody] = useState("");
  const [noteMode, setNoteMode] = useState(false);
  const [highlighted, setHighlighted] = useState(0);
  const [pickerClosed, setPickerClosed] = useState(false);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const suggestReply = useSuggestReply();
  const { canSuggest } = useAiPermissions();
  const changeNote = useChangeNote(conversationId);
  const { data: replies = [] } = useQuickReplies();

  // Sem permissão de enviar, o campo serve só para anotar.
  const isNote = canNote && (noteMode || !canSend);
  const matches = isNote || pickerClosed ? null : matchQuickReplies(body, replies);
  const pickerOpen = matches !== null;
  const active = matches?.[Math.min(highlighted, matches.length - 1)];
  const busy = isNote ? changeNote.isPending : sending || !canSend;

  const change = (value: string) => {
    setBody(value);
    setHighlighted(0);
    setPickerClosed(false);
  };

  const pick = (reply: QuickReply) => {
    change(fillVariables(reply.body, customer));
    inputRef.current?.focus();
  };

  const submit = () => {
    const trimmed = body.trim();
    if (!trimmed || busy) return;
    if (isNote) {
      // Só limpa depois de gravar: se falhar, o texto continua no campo.
      changeNote.mutate({ type: "add", body: trimmed }, { onSuccess: () => change("") });
      return;
    }
    onSend(trimmed);
    change("");
  };

  const handleKeyDown = (e: KeyboardEvent<HTMLTextAreaElement>) => {
    // Enter que confirma acento ou sugestão do teclado não envia.
    if (e.nativeEvent.isComposing) return;
    if (matches) {
      if (e.key === "Escape") {
        e.preventDefault();
        setPickerClosed(true);
        return;
      }
      if (matches.length > 0 && (e.key === "ArrowDown" || e.key === "ArrowUp")) {
        e.preventDefault();
        const step = e.key === "ArrowDown" ? 1 : -1;
        setHighlighted((i) => (i + step + matches.length) % matches.length);
        return;
      }
      if (active && (e.key === "Enter" || e.key === "Tab")) {
        e.preventDefault();
        pick(active);
        return;
      }
    }
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      submit();
    }
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    submit();
  };

  return (
    <form
      onSubmit={handleSubmit}
      className={cn("relative border-t p-3", isNote && "bg-amber-50 dark:bg-amber-950/30")}
    >
      {matches && (
        <div className="absolute inset-x-3 bottom-full z-10 mb-1 max-h-60 overflow-y-auto rounded-md border bg-popover text-popover-foreground shadow-md">
          {matches.length === 0 ? (
            <p role="status" className="px-3 py-2 text-sm text-muted-foreground">
              {replies.length === 0 ? t("quick.empty") : t("quick.noMatch")}
            </p>
          ) : (
            <ul id="quick-replies" role="listbox" aria-label={t("quick.title")}>
              {matches.map((r) => (
                <li
                  key={r.id}
                  id={`quick-reply-${r.id}`}
                  role="option"
                  aria-selected={r.id === active?.id}
                  className={cn(
                    "cursor-pointer px-3 py-2 text-sm",
                    r.id === active?.id && "bg-accent text-accent-foreground",
                  )}
                  // Mantém o foco no campo.
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => pick(r)}
                >
                  <span className="font-medium">/{r.shortcut}</span>
                  <span className="block truncate text-muted-foreground">{r.body}</span>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
      {isNote && (
        <p className="mb-2 text-xs font-medium text-amber-800 dark:text-amber-200">
          {t("note.hint")}
        </p>
      )}
      <div className="flex items-end gap-2">
        {canNote && canSend && (
          <Button
            type="button"
            variant={isNote ? "default" : "outline"}
            size="icon"
            className="shrink-0"
            aria-label={t("note.toggle")}
            title={t("note.toggle")}
            aria-pressed={isNote}
            onClick={() => {
              setNoteMode(!noteMode);
              inputRef.current?.focus();
            }}
          >
            <StickyNote className="h-4 w-4" />
          </Button>
        )}
        {!isNote && canSend && (
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="shrink-0"
            aria-label={t("quick.title")}
            title={t("quick.open")}
            // O atalho ocupa o campo inteiro: com texto digitado, ele seria perdido.
            disabled={body !== "" && !pickerOpen}
            onClick={() => {
              change(pickerOpen ? "" : "/");
              inputRef.current?.focus();
            }}
          >
            <Zap className="h-4 w-4" />
          </Button>
        )}
        {onSchedule && (!isNote || !canSend) && (
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="shrink-0"
            aria-label={t("schedule.title")}
            title={t("schedule.title")}
            // Sem poder enviar, o texto do campo é uma anotação: não vai para o cliente.
            onClick={() => (isNote ? onSchedule("", () => {}) : onSchedule(body, () => change("")))}
          >
            <CalendarClock className="h-4 w-4" />
          </Button>
        )}
        {!isNote && canSuggest && (
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="shrink-0"
            aria-label={t("conv.suggest")}
            title={t("conv.suggest")}
            disabled={suggestReply.isPending}
            onClick={() =>
              suggestReply.mutate(conversationId, { onSuccess: (res) => change(res.suggestion) })
            }
          >
            {suggestReply.isPending ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <Sparkles className="h-4 w-4" />
            )}
          </Button>
        )}
        <Textarea
          ref={inputRef}
          value={body}
          onChange={(e) => change(e.target.value)}
          onKeyDown={handleKeyDown}
          placeholder={isNote ? t("note.placeholder") : t("conv.composer")}
          aria-label={isNote ? t("note.placeholder") : t("conv.composer")}
          aria-controls={active ? "quick-replies" : undefined}
          aria-activedescendant={active ? `quick-reply-${active.id}` : undefined}
          rows={Math.min(6, body.split("\n").length)}
          maxLength={isNote ? NOTE_MAX : MESSAGE_MAX}
          disabled={!isNote && (!canSend || sending)}
          className="max-h-40 min-h-10 resize-none [field-sizing:content]"
        />
        <Button
          type="submit"
          size="icon"
          className="shrink-0"
          aria-label={isNote ? t("note.save") : t("conv.send")}
          disabled={busy || !body.trim()}
        >
          <Send className="h-4 w-4" />
        </Button>
      </div>
    </form>
  );
}
