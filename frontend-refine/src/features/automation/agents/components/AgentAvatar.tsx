import { cn } from "@/lib/utils";
import type { AvatarCategory } from "../types/agents.types";
import { findAvatar } from "./avatars";

export function AgentAvatar({
  category,
  avatarId,
  className,
}: {
  category: AvatarCategory;
  avatarId: string | null;
  className?: string;
}) {
  const avatar = findAvatar(category, avatarId);
  return (
    <span
      aria-hidden
      className={cn(
        "flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-xl",
        avatar.bg,
        className,
      )}
    >
      {avatar.glyph}
    </span>
  );
}
