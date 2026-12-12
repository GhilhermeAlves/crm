import { cn } from "@/lib/utils";

/** Iniciais do nome (até duas letras); número de telefone vira o ícone de pessoa genérico. */
export function initials(name: string | null | undefined): string {
  const words = (name ?? "")
    .replace(/[^A-Za-zÀ-ÿ\s]/g, " ")
    .trim()
    .split(/\s+/)
    .filter(Boolean);
  if (words.length === 0) return "?";
  return (words[0][0] + (words.length > 1 ? words[words.length - 1][0] : "")).toUpperCase();
}

/** Círculo com as iniciais, na cor derivada do nome (a mesma pessoa tem sempre a mesma cor). */
export function PersonAvatar({
  name,
  src,
  className,
}: {
  name: string | null;
  /** Foto do perfil; sem ela, as iniciais. */
  src?: string | null;
  className?: string;
}) {
  if (src) {
    return (
      // eslint-disable-next-line @next/next/no-img-element
      <img
        src={src}
        alt=""
        aria-hidden
        className={cn("h-8 w-8 shrink-0 rounded-full object-cover", className)}
      />
    );
  }
  let hash = 0;
  for (const ch of name ?? "") hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  return (
    <span
      aria-hidden
      className={cn(
        "flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-xs font-semibold text-white",
        className,
      )}
      style={{ backgroundColor: `hsl(${hash % 360} 55% 45%)` }}
    >
      {initials(name)}
    </span>
  );
}
