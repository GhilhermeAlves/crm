import type { SVGProps } from "react";
import type { ConversationQueueState } from "../../types/omnichannel.types";

type IconProps = SVGProps<SVGSVGElement>;

/** Base comum: 24×24, traço na cor do texto e preenchimento suave da cor da marca. */
function Base({ children, ...props }: IconProps) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.8}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden
      {...props}
    >
      {children}
    </svg>
  );
}

const SOFT = "hsl(var(--primary) / 0.15)";

/** Minhas: bandeja com a conversa de quem atende. */
export function MineIcon(props: IconProps) {
  return (
    <Base {...props}>
      <path
        d="M3 13.5 5.4 5.6A2 2 0 0 1 7.3 4.2h9.4a2 2 0 0 1 1.9 1.4L21 13.5V18a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"
        fill={SOFT}
      />
      <path d="M3 13.5h4.5l1.5 2.5h6l1.5-2.5H21" />
      <circle cx="12" cy="9" r="2" />
    </Base>
  );
}

/** Aguardando: ampulheta, o cliente espera alguém assumir. */
export function WaitingIcon(props: IconProps) {
  return (
    <Base {...props}>
      <path d="M6.5 3h11M6.5 21h11" />
      <path d="M7.5 3v3.2a4.5 4.5 0 0 0 1.8 3.6L12 12l2.7-2.2a4.5 4.5 0 0 0 1.8-3.6V3" />
      <path
        d="M7.5 21v-3.2a4.5 4.5 0 0 1 1.8-3.6L12 12l2.7 2.2a4.5 4.5 0 0 1 1.8 3.6V21"
        fill={SOFT}
      />
    </Base>
  );
}

/** Léo: o leãozinho do assistente, sempre colorido. */
export function LionIcon(props: IconProps) {
  const petals = Array.from({ length: 10 }, (_, i) => {
    const a = (i * Math.PI) / 5;
    return { x: 12 + Math.cos(a) * 7.2, y: 12.5 + Math.sin(a) * 7.2 };
  });
  return (
    <svg viewBox="0 0 24 24" aria-hidden {...props}>
      {/* Juba */}
      {petals.map((p, i) => (
        <circle key={i} cx={p.x} cy={p.y} r={3.2} fill="#F59E0B" />
      ))}
      <circle cx="12" cy="12.5" r="7.2" fill="#F59E0B" />
      {/* Orelhas e rosto */}
      <circle cx="7.6" cy="7.9" r="1.9" fill="#FCD34D" stroke="#B45309" strokeWidth="0.8" />
      <circle cx="16.4" cy="7.9" r="1.9" fill="#FCD34D" stroke="#B45309" strokeWidth="0.8" />
      <circle cx="12" cy="12.8" r="5.4" fill="#FDE68A" stroke="#B45309" strokeWidth="0.8" />
      {/* Olhos, focinho e sorriso */}
      <circle cx="10" cy="11.8" r="0.85" fill="#422006" />
      <circle cx="14" cy="11.8" r="0.85" fill="#422006" />
      <path d="M11 13.6h2l-1 1.1z" fill="#7C2D12" />
      <path
        d="M10.4 15.3c.5.6 1 .8 1.6.8s1.1-.2 1.6-.8"
        fill="none"
        stroke="#7C2D12"
        strokeWidth="0.8"
        strokeLinecap="round"
      />
    </svg>
  );
}

/** Em espera: relógio com pausa, a conversa volta sozinha na hora marcada. */
export function SnoozedIcon(props: IconProps) {
  return (
    <Base {...props}>
      <circle cx="12" cy="13" r="7.5" fill={SOFT} />
      <path d="M10.3 10.5v5M13.7 10.5v5" />
      <path d="M5 4.5 3 6.5M19 4.5l2 2" />
    </Base>
  );
}

/** Finalizadas: selo com o visto. */
export function ResolvedIcon(props: IconProps) {
  return (
    <Base {...props}>
      <path
        d="M12 2.8l2.2 1.6 2.7-.2.9 2.6 2.3 1.5-.8 2.6.8 2.6-2.3 1.5-.9 2.6-2.7-.2L12 19.2l-2.2-1.6-2.7.2-.9-2.6-2.3-1.5.8-2.6-.8-2.6 2.3-1.5.9-2.6 2.7.2z"
        fill={SOFT}
      />
      <path d="m8.8 11 2.2 2.2 4.2-4.4" />
      <path d="M8.5 18.5 7.5 22l4.5-1.6 4.5 1.6-1-3.5" />
    </Base>
  );
}

/** Todas: pilha de conversas. */
export function AllIcon(props: IconProps) {
  return (
    <Base {...props}>
      <rect x="3" y="9" width="18" height="11" rx="2.5" fill={SOFT} />
      <path d="M5.5 6h13M8 3h8" />
    </Base>
  );
}

export const TAB_ICONS: Record<ConversationQueueState, (props: IconProps) => JSX.Element> = {
  MINE: MineIcon,
  PENDING: WaitingIcon,
  AI: LionIcon,
  SNOOZED: SnoozedIcon,
  RESOLVED: ResolvedIcon,
  ALL: AllIcon,
};
