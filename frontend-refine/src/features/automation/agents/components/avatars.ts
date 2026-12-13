import type { AvatarCategory } from "../types/agents.types";

export type AvatarOption = { id: string; glyph: string; bg: string };

/** Avatares dos agentes, em 4 categorias. O id é gravado em agent_profiles.avatar_id. */
export const AVATARS: Record<AvatarCategory, AvatarOption[]> = {
  PESSOAS: [
    { id: "pessoa-01", glyph: "👩‍💼", bg: "bg-rose-100" },
    { id: "pessoa-03", glyph: "👨‍💼", bg: "bg-sky-100" },
    { id: "pessoa-05", glyph: "🧑‍💻", bg: "bg-amber-100" },
    { id: "pessoa-07", glyph: "👩‍🦱", bg: "bg-violet-100" },
    { id: "pessoa-09", glyph: "👨‍🦳", bg: "bg-emerald-100" },
    { id: "pessoa-11", glyph: "🧑‍🦰", bg: "bg-orange-100" },
  ],
  ILUSTRADO: [
    { id: "ilustrado-02", glyph: "🦊", bg: "bg-orange-100" },
    { id: "ilustrado-04", glyph: "🐼", bg: "bg-slate-100" },
    { id: "ilustrado-05", glyph: "🦉", bg: "bg-amber-100" },
    { id: "ilustrado-06", glyph: "🐙", bg: "bg-pink-100" },
    { id: "ilustrado-07", glyph: "🦁", bg: "bg-yellow-100" },
    { id: "ilustrado-08", glyph: "🐝", bg: "bg-lime-100" },
  ],
  ROBOS: [
    { id: "robo-01", glyph: "🤖", bg: "bg-sky-100" },
    { id: "robo-02", glyph: "🤖", bg: "bg-emerald-100" },
    { id: "robo-03", glyph: "🤖", bg: "bg-violet-100" },
    { id: "robo-04", glyph: "🤖", bg: "bg-amber-100" },
    { id: "robo-05", glyph: "👾", bg: "bg-indigo-100" },
    { id: "robo-06", glyph: "🛸", bg: "bg-slate-100" },
  ],
  EMOJIS: [
    { id: "emoji-sorriso", glyph: "😄", bg: "bg-yellow-100" },
    { id: "emoji-sacola", glyph: "🛍️", bg: "bg-pink-100" },
    { id: "emoji-tesoura", glyph: "✂️", bg: "bg-rose-100" },
    { id: "emoji-caixa", glyph: "📦", bg: "bg-amber-100" },
    { id: "emoji-estrela", glyph: "⭐", bg: "bg-yellow-100" },
    { id: "emoji-raio", glyph: "⚡", bg: "bg-sky-100" },
  ],
};

export const AVATAR_CATEGORY_LABELS: Record<AvatarCategory, string> = {
  PESSOAS: "Pessoas",
  ILUSTRADO: "Ilustrado",
  ROBOS: "Robôs",
  EMOJIS: "Emojis",
};

export function findAvatar(category: AvatarCategory, id: string | null): AvatarOption {
  const list = AVATARS[category] ?? AVATARS.ROBOS;
  return list.find((a) => a.id === id) ?? list[0];
}
