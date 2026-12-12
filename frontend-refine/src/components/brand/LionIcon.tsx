import { forwardRef } from "react";
import type { LucideIcon, LucideProps } from "lucide-react";
import { cn } from "@/lib/utils";

type LionProps = LucideProps & {
  /** Juba balançando ao vento (botão do assistente). Parado se o sistema pedir menos movimento. */
  animated?: boolean;
};

/** Pontos da juba, em volta do rosto. */
const MANE = Array.from({ length: 10 }, (_, i) => {
  const a = (i * Math.PI) / 5;
  return { x: 12 + Math.cos(a) * 7.2, y: 12.5 + Math.sin(a) * 7.2 };
});

/**
 * O leãozinho do Léo, o assistente. Em preto e branco; aceita as mesmas
 * propriedades dos ícones do menu, para entrar no lugar de qualquer um deles.
 */
export const LionIcon = forwardRef<SVGSVGElement, LionProps>(function LionIcon(
  // Cor, traço e tamanho dos ícones de linha não se aplicam ao leão.
  {
    color: _color,
    strokeWidth: _strokeWidth,
    absoluteStrokeWidth: _absolute,
    size,
    animated,
    ...props
  },
  ref,
) {
  return (
    <svg
      ref={ref}
      viewBox="0 0 24 24"
      width={size ?? 24}
      height={size ?? 24}
      aria-hidden
      {...props}
    >
      <g style={{ transformOrigin: "12px 20px", transformBox: "view-box" }}>
        <g
          className={cn(animated && "motion-safe:animate-lion-wind")}
          style={{ transformOrigin: "12px 20px", transformBox: "view-box" }}
        >
          {MANE.map((p, i) => (
            <circle key={i} cx={p.x} cy={p.y} r={3.2} fill="#1F2937" />
          ))}
          <circle cx="12" cy="12.5" r="7.2" fill="#1F2937" />
        </g>
        <circle cx="7.6" cy="7.9" r="1.9" fill="#FFFFFF" stroke="#111827" strokeWidth="0.8" />
        <circle cx="16.4" cy="7.9" r="1.9" fill="#FFFFFF" stroke="#111827" strokeWidth="0.8" />
        <circle cx="12" cy="12.8" r="5.4" fill="#FFFFFF" stroke="#111827" strokeWidth="0.8" />
        <g style={{ transformOrigin: "12px 11.8px", transformBox: "view-box" }}>
          <circle cx="10" cy="11.8" r="0.85" fill="#111827" />
          <circle cx="14" cy="11.8" r="0.85" fill="#111827" />
        </g>
        <path d="M11 13.6h2l-1 1.1z" fill="#111827" />
        <path
          d="M10.4 15.3c.5.6 1 .8 1.6.8s1.1-.2 1.6-.8"
          fill="none"
          stroke="#111827"
          strokeWidth="0.8"
          strokeLinecap="round"
        />
      </g>
    </svg>
  );
}) as LucideIcon & ((props: LionProps) => JSX.Element);
