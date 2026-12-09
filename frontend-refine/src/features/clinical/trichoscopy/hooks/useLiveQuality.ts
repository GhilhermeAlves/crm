"use client";

import { useEffect, useRef, useState, type RefObject } from "react";
import type { ImageQuality } from "@/features/clinical/trichology/types/trichology.types";
import { measureVideoFrame, stabilize } from "@/features/clinical/trichology/utils/imageQuality";

const INTERVAL_MS = 400;

/**
 * Foco, luz e reflexo medidos no navegador enquanto a câmera está aberta (sem IA e sem
 * enviar nada ao servidor). Devolve null enquanto não há leitura.
 */
export function useLiveQuality(
  videoRef: RefObject<HTMLVideoElement | null>,
  enabled: boolean,
  zoom: number,
): ImageQuality | null {
  const [status, setStatus] = useState<ImageQuality | null>(null);
  const zoomRef = useRef(zoom);
  zoomRef.current = zoom;

  useEffect(() => {
    if (!enabled) {
      setStatus(null);
      return;
    }
    const scratch = document.createElement("canvas");
    let shown: ImageQuality | null = null;
    let pending: { status: ImageQuality; count: number } | null = null;
    const timer = window.setInterval(() => {
      const video = videoRef.current;
      if (!video || document.hidden) return;
      const report = measureVideoFrame(video, zoomRef.current, scratch);
      if (!report) return;
      const next = stabilize(shown, pending, report.status);
      pending = next.pending;
      if (next.shown !== shown) {
        shown = next.shown;
        setStatus(shown);
      }
    }, INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [enabled, videoRef]);

  return status;
}
