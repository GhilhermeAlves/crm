import { useState } from "react";
import { Smile } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";

/** Os mais usados no atendimento; sem biblioteca, para não pesar a tela. */
export const EMOJIS = [
  "😀",
  "😁",
  "😂",
  "🙂",
  "😉",
  "😊",
  "😍",
  "😘",
  "🤗",
  "🤔",
  "😅",
  "😢",
  "😭",
  "😡",
  "😮",
  "😴",
  "🙏",
  "👍",
  "👎",
  "👏",
  "🙌",
  "👋",
  "💪",
  "🤝",
  "✌️",
  "👌",
  "❤️",
  "💜",
  "💙",
  "💚",
  "🔥",
  "✨",
  "🎉",
  "🎂",
  "🌟",
  "⭐",
  "✅",
  "❌",
  "⚠️",
  "❗",
  "❓",
  "📅",
  "⏰",
  "📍",
  "📞",
  "💬",
  "📎",
  "💰",
];

export function EmojiPicker({
  onPick,
  disabled,
}: {
  onPick: (emoji: string) => void;
  disabled?: boolean;
}) {
  const [open, setOpen] = useState(false);
  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger asChild>
        <Button
          type="button"
          variant="ghost"
          size="icon"
          className="h-9 w-9 shrink-0"
          aria-label={t("emoji.open")}
          title={t("emoji.open")}
          disabled={disabled}
        >
          <Smile className="h-4 w-4" />
        </Button>
      </PopoverTrigger>
      <PopoverContent align="start" side="top" className="w-auto p-2">
        <div role="group" aria-label={t("emoji.open")} className="grid grid-cols-8 gap-0.5">
          {EMOJIS.map((emoji) => (
            <button
              key={emoji}
              type="button"
              className="flex h-8 w-8 items-center justify-center rounded-md text-lg hover:bg-accent focus-visible:bg-accent focus-visible:outline-none"
              aria-label={emoji}
              onClick={() => {
                onPick(emoji);
                setOpen(false);
              }}
            >
              {emoji}
            </button>
          ))}
        </div>
      </PopoverContent>
    </Popover>
  );
}
