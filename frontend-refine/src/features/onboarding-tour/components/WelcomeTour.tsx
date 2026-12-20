"use client";

import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Sparkles, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import { cn } from "@/lib/utils";
import { OnboardingTourService } from "../service";
import { buildTourSteps } from "../tourSteps";

const QUERY_KEY = ["me", "tour"];
const CARD_WIDTH = 340;
const GAP = 14;
const MARGIN = 16;
/** Movimento "corporate" (skill motion-design): curva única para tudo o que se move. */
const EASE = "cubic-bezier(0.2, 0, 0, 1)";

type Rect = { top: number; left: number; width: number; height: number };

/** Item do menu que corresponde à etapa: data-tour explícito ou o link do menu lateral. */
function findTarget(href: string): HTMLElement | null {
  const candidates = Array.from(
    document.querySelectorAll<HTMLElement>(
      `[data-tour="${href}"], nav a[href="${href}"], aside a[href="${href}"]`,
    ),
  );
  return (
    candidates.find((el) => {
      const r = el.getBoundingClientRect();
      return r.width > 0 && r.height > 0;
    }) ?? null
  );
}

function spotlightFor(el: HTMLElement): Rect {
  const r = el.getBoundingClientRect();
  const pad = 6;
  return {
    top: r.top - pad,
    left: r.left - pad,
    width: r.width + pad * 2,
    height: r.height + pad * 2,
  };
}

/** Balão ao lado do destaque (à direita; sem espaço, embaixo), sempre dentro da tela. */
function cardPosition(rect: Rect | null, cardHeight: number) {
  const vw = window.innerWidth;
  const vh = window.innerHeight;
  const width = Math.min(CARD_WIDTH, vw - MARGIN * 2);
  if (!rect) {
    return { top: Math.max(MARGIN, (vh - cardHeight) / 2), left: (vw - width) / 2, width };
  }
  const clampTop = (t: number) => Math.min(Math.max(t, MARGIN), vh - cardHeight - MARGIN);
  const clampLeft = (l: number) => Math.min(Math.max(l, MARGIN), vw - width - MARGIN);
  if (rect.left + rect.width + GAP + width <= vw - MARGIN) {
    return { top: clampTop(rect.top), left: rect.left + rect.width + GAP, width };
  }
  return { top: clampTop(rect.top + rect.height + GAP), left: clampLeft(rect.left), width };
}

/**
 * Tour de boas-vindas: aparece uma vez por usuário no primeiro acesso (V218). Com Canais, começa
 * pelo WhatsApp; sem ele, por cadastrar uma pessoa e iniciar um atendimento. Pode ser concluído
 * ou pulado; o estado fica salvo no servidor.
 */
export function WelcomeTour() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { isEnabled, enabledModules } = useActiveCompanyModules();
  const tour = useQuery({
    queryKey: QUERY_KEY,
    queryFn: () => OnboardingTourService.state(),
    staleTime: Infinity,
    retry: false,
  });
  const finish = useMutation({
    mutationFn: (skipped: boolean) => OnboardingTourService.finish(skipped),
    onSettled: () => queryClient.setQueryData(QUERY_KEY, { completed: true }),
  });

  // Espera os módulos carregarem: a primeira etapa depende do módulo de Canais.
  const ready = !!enabledModules && tour.data?.completed === false;
  const steps = useMemo(() => buildTourSteps(isEnabled("CHANNELS")), [isEnabled]);
  const [index, setIndex] = useState(0);
  const [closing, setClosing] = useState(false);

  const close = useCallback(
    (skipped: boolean) => {
      if (finish.isPending || closing) return;
      setClosing(true);
      finish.mutate(skipped);
    },
    [finish, closing],
  );

  if (!ready || finish.isSuccess) return null;
  const step = steps[Math.min(index, steps.length - 1)];
  const last = index >= steps.length - 1;

  return (
    <TourOverlay
      key="welcome-tour"
      stepKey={step.id}
      target={step.target}
      title={step.title}
      text={step.text}
      position={`${index + 1} de ${steps.length}`}
      closing={closing}
      canGoBack={index > 0}
      last={last}
      action={step.action}
      onBack={() => setIndex((i) => Math.max(i - 1, 0))}
      onNext={() => (last ? close(false) : setIndex((i) => i + 1))}
      onSkip={() => close(true)}
      onAction={(href) => router.push(href)}
    />
  );
}

function TourOverlay({
  stepKey,
  target,
  title,
  text,
  position,
  closing,
  canGoBack,
  last,
  action,
  onBack,
  onNext,
  onSkip,
  onAction,
}: {
  stepKey: string;
  target?: string;
  title: string;
  text: string;
  position: string;
  closing: boolean;
  canGoBack: boolean;
  last: boolean;
  action?: { label: string; href: string };
  onBack: () => void;
  onNext: () => void;
  onSkip: () => void;
  onAction: (href: string) => void;
}) {
  const cardRef = useRef<HTMLDivElement>(null);
  const [rect, setRect] = useState<Rect | null>(null);
  const [cardHeight, setCardHeight] = useState(220);
  const [shown, setShown] = useState(false);

  // Mede o destaque e acompanha rolagem/redimensionamento.
  useLayoutEffect(() => {
    const measure = () => {
      const el = target ? findTarget(target) : null;
      if (el) el.scrollIntoView({ block: "nearest" });
      setRect(el ? spotlightFor(el) : null);
      if (cardRef.current) setCardHeight(cardRef.current.offsetHeight);
    };
    measure();
    window.addEventListener("resize", measure);
    window.addEventListener("scroll", measure, true);
    return () => {
      window.removeEventListener("resize", measure);
      window.removeEventListener("scroll", measure, true);
    };
  }, [target, stepKey]);

  // Entrada do balão a cada etapa: aparece subindo 8px (240ms); a saída é mais curta (160ms).
  useEffect(() => {
    setShown(false);
    const frame = requestAnimationFrame(() => setShown(true));
    cardRef.current?.focus();
    return () => cancelAnimationFrame(frame);
  }, [stepKey]);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onSkip();
      if (e.key === "ArrowRight") onNext();
      if (e.key === "ArrowLeft" && canGoBack) onBack();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onSkip, onNext, onBack, canGoBack]);

  const visible = shown && !closing;
  const pos = typeof window === "undefined" ? null : cardPosition(rect, cardHeight);

  return (
    <div className="fixed inset-0 z-[100]" data-testid="welcome-tour">
      {/* Fundo: escurece a tela e deixa um "buraco" no item destacado. */}
      {rect ? (
        <div
          aria-hidden
          className="pointer-events-none fixed rounded-lg motion-reduce:transition-none"
          style={{
            top: rect.top,
            left: rect.left,
            width: rect.width,
            height: rect.height,
            boxShadow: "0 0 0 9999px rgba(15, 23, 42, 0.55)",
            opacity: closing ? 0 : 1,
            transition: `top 320ms ${EASE}, left 320ms ${EASE}, width 320ms ${EASE}, height 320ms ${EASE}, opacity 160ms ease-in`,
          }}
        >
          {/* Camada ambiente: anel que respira devagar em volta do destaque. */}
          <span className="absolute inset-0 animate-pulse rounded-lg ring-2 ring-crm-primary/70 motion-reduce:animate-none" />
        </div>
      ) : (
        <div
          aria-hidden
          className="fixed inset-0 bg-slate-900/55 motion-reduce:transition-none"
          style={{ opacity: closing ? 0 : 1, transition: "opacity 160ms ease-in" }}
        />
      )}

      <div
        ref={cardRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby="welcome-tour-title"
        aria-describedby="welcome-tour-text"
        tabIndex={-1}
        className={cn(
          "fixed rounded-xl border bg-background p-4 shadow-xl outline-none motion-reduce:transition-none",
          visible ? "translate-y-0 opacity-100" : "translate-y-2 opacity-0",
        )}
        style={{
          top: pos?.top,
          left: pos?.left,
          width: pos?.width ?? CARD_WIDTH,
          transition: visible
            ? `opacity 240ms ${EASE}, transform 240ms ${EASE}, top 320ms ${EASE}, left 320ms ${EASE}`
            : "opacity 160ms ease-in, transform 160ms ease-in",
        }}
      >
        <div className="mb-2 flex items-start justify-between gap-2">
          <h2 id="welcome-tour-title" className="flex items-center gap-2 text-base font-semibold">
            <Sparkles className="h-4 w-4 text-crm-primary" />
            {title}
          </h2>
          <button
            type="button"
            aria-label="Pular tour"
            className="rounded p-1 text-muted-foreground hover:bg-muted"
            onClick={onSkip}
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <p id="welcome-tour-text" className="text-sm text-muted-foreground">
          {text}
        </p>
        {action && (
          <Button
            variant="link"
            className="mt-1 h-auto p-0 text-sm"
            onClick={() => onAction(action.href)}
          >
            {action.label}
          </Button>
        )}
        <div className="mt-4 flex items-center justify-between gap-2">
          <span className="text-xs text-muted-foreground">{position}</span>
          <div className="flex gap-2">
            {!last && (
              <Button variant="ghost" size="sm" onClick={onSkip}>
                Pular
              </Button>
            )}
            {canGoBack && (
              <Button variant="outline" size="sm" onClick={onBack}>
                Voltar
              </Button>
            )}
            <Button size="sm" onClick={onNext}>
              {last ? "Concluir" : "Próximo"}
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
}
