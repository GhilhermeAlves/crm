"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { Loader2 } from "lucide-react";
import {
  AlertDialog,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Button } from "@/components/ui/button";
import { logoutWithGateway, refreshGatewaySession } from "@/lib/gateway-auth";
import { notifySessionEnded, onSessionEnded } from "@/lib/session-events";
import {
  LAST_ACTIVITY_KEY,
  SESSION_PRIVACY_OVERLAY,
  loginPathForCurrentPage,
  parseLastActivity,
  resolveIdlePhase,
  type IdlePhase,
} from "../lib/session-idle";

/** Eventos que contam como uso do CRM. */
const ACTIVITY_EVENTS = ["pointerdown", "keydown", "wheel", "touchstart", "mousemove"] as const;

/** Intervalo mínimo entre gravações da atividade no localStorage. */
const ACTIVITY_WRITE_THROTTLE_MS = 5_000;

const TICK_MS = 1_000;

function readLastActivity(): number | null {
  try {
    return parseLastActivity(window.localStorage.getItem(LAST_ACTIVITY_KEY));
  } catch {
    return null;
  }
}

function writeLastActivity(value: number): void {
  try {
    window.localStorage.setItem(LAST_ACTIVITY_KEY, String(value));
  } catch {
    // localStorage indisponível (modo privado restrito): vale só a memória.
  }
}

/**
 * Depois de 1h sem uso, mostra um aviso com contagem regressiva de 1 minuto.
 * "Continuar conectado" renova a sessão no gateway; sem resposta (ou "Sair"),
 * encerra a sessão e volta ao login para um acesso novo.
 */
export function SessionIdleGuard() {
  const lastActivityRef = useRef<number>(Date.now());
  const lastWriteRef = useRef<number>(0);
  const phaseRef = useRef<IdlePhase["phase"]>("active");
  const leavingRef = useRef(false);
  const [state, setState] = useState<IdlePhase>({ phase: "active" });
  const [renewing, setRenewing] = useState(false);

  const markActivity = useCallback((force = false) => {
    const now = Date.now();
    lastActivityRef.current = now;
    if (force || now - lastWriteRef.current >= ACTIVITY_WRITE_THROTTLE_MS) {
      lastWriteRef.current = now;
      writeLastActivity(now);
    }
  }, []);

  const endSession = useCallback(() => {
    if (leavingRef.current) return;
    leavingRef.current = true;
    logoutWithGateway(loginPathForCurrentPage());
  }, []);

  const evaluate = useCallback(() => {
    if (leavingRef.current) return;
    // Outra aba pode ter registrado uso mais recente.
    const shared = readLastActivity();
    if (shared && shared > lastActivityRef.current) {
      lastActivityRef.current = shared;
    }
    const next = resolveIdlePhase(lastActivityRef.current, Date.now());
    phaseRef.current = next.phase;
    if (next.phase === "expired") {
      endSession();
      return;
    }
    setState((prev) => {
      if (prev.phase === next.phase) {
        if (next.phase !== "warning") return prev;
        if (prev.phase === "warning" && prev.secondsLeft === next.secondsLeft) return prev;
      }
      return next;
    });
  }, [endSession]);

  // Com o aviso de novo login aberto, a contagem de inatividade para.
  useEffect(
    () =>
      onSessionEnded(
        () => {
          leavingRef.current = true;
          phaseRef.current = "active";
          setState({ phase: "active" });
        },
        { passive: true },
      ),
    [],
  );

  useEffect(() => {
    markActivity(true);

    // Com o aviso aberto, mexer o mouse não conta: só o botão confirma.
    const onActivity = () => {
      if (phaseRef.current === "active") markActivity();
    };
    const onVisible = () => {
      if (document.visibilityState === "visible") evaluate();
    };
    const onStorage = (event: StorageEvent) => {
      if (event.key === LAST_ACTIVITY_KEY) evaluate();
    };

    ACTIVITY_EVENTS.forEach((name) => window.addEventListener(name, onActivity, { passive: true }));
    document.addEventListener("visibilitychange", onVisible);
    window.addEventListener("storage", onStorage);
    const timer = window.setInterval(evaluate, TICK_MS);

    return () => {
      ACTIVITY_EVENTS.forEach((name) => window.removeEventListener(name, onActivity));
      document.removeEventListener("visibilitychange", onVisible);
      window.removeEventListener("storage", onStorage);
      window.clearInterval(timer);
    };
  }, [evaluate, markActivity]);

  const handleContinue = useCallback(async () => {
    setRenewing(true);
    const renewed = await refreshGatewaySession();
    setRenewing(false);
    if (!renewed) {
      // Sessão já encerrada no servidor (ex.: limite de 4h): o aviso de novo
      // login explica; sem ele, sai direto.
      phaseRef.current = "active";
      setState({ phase: "active" });
      if (notifySessionEnded()) {
        leavingRef.current = true;
      } else {
        endSession();
      }
      return;
    }
    markActivity(true);
    phaseRef.current = "active";
    setState({ phase: "active" });
  }, [endSession, markActivity]);

  const open = state.phase === "warning";
  const secondsLeft = state.phase === "warning" ? state.secondsLeft : 0;

  return (
    <AlertDialog open={open}>
      <AlertDialogContent
        overlayClassName={SESSION_PRIVACY_OVERLAY}
        onEscapeKeyDown={(event) => event.preventDefault()}
      >
        <AlertDialogHeader>
          <AlertDialogTitle>Você ainda está aí?</AlertDialogTitle>
          <AlertDialogDescription>
            Por segurança, sua sessão será encerrada por inatividade em{" "}
            <strong className="tabular-nums text-foreground" aria-live="polite">
              {secondsLeft} {secondsLeft === 1 ? "segundo" : "segundos"}
            </strong>
            . Deseja continuar conectado?
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <Button variant="outline" onClick={endSession} disabled={renewing}>
            Sair
          </Button>
          <Button onClick={handleContinue} disabled={renewing} autoFocus>
            {renewing && <Loader2 className="mr-2 h-4 w-4 animate-spin" aria-hidden="true" />}
            Continuar conectado
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
