import type { ImageQuality } from "../types/trichology.types";

/** Limiares da checagem determinística (doc v1.2, seção 3.1): avisam, não bloqueiam. */
export const QUALITY_THRESHOLDS = {
  /** Variância do Laplaciano abaixo disso: foto desfocada. */
  minSharpness: 60,
  /** Brilho médio (0–255) abaixo disso: foto escura. */
  minBrightness: 45,
  /** Fração de pixels estourados (≥ 250) acima disso: reflexo. */
  maxGlare: 0.08,
} as const;

export type QualityReport = {
  status: ImageQuality;
  sharpness: number;
  brightness: number;
  glare: number;
};

/** Mede foco, exposição e reflexo de uma imagem em tons de cinza (Uint8 por pixel). */
export function measureGray(gray: Uint8ClampedArray, width: number, height: number): QualityReport {
  let sum = 0;
  let saturated = 0;
  for (let i = 0; i < gray.length; i++) {
    sum += gray[i];
    if (gray[i] >= 250) saturated++;
  }
  const brightness = gray.length ? sum / gray.length : 0;
  const glare = gray.length ? saturated / gray.length : 0;

  let lapSum = 0;
  let lapSq = 0;
  let count = 0;
  for (let y = 1; y < height - 1; y++) {
    for (let x = 1; x < width - 1; x++) {
      const i = y * width + x;
      const lap = gray[i - width] + gray[i + width] + gray[i - 1] + gray[i + 1] - 4 * gray[i];
      lapSum += lap;
      lapSq += lap * lap;
      count++;
    }
  }
  const mean = count ? lapSum / count : 0;
  const sharpness = count ? lapSq / count - mean * mean : 0;

  let status: ImageQuality = "OK";
  if (brightness < QUALITY_THRESHOLDS.minBrightness) status = "DARK";
  else if (glare > QUALITY_THRESHOLDS.maxGlare) status = "GLARE";
  else if (sharpness < QUALITY_THRESHOLDS.minSharpness) status = "BLURRED";
  return { status, sharpness, brightness, glare };
}

/** Reduz o canvas para ~480 px de largura e mede a qualidade. */
export function measureCanvas(source: HTMLCanvasElement): QualityReport | null {
  const scale = Math.min(1, 480 / (source.width || 1));
  const width = Math.max(3, Math.round(source.width * scale));
  const height = Math.max(3, Math.round(source.height * scale));
  const small = document.createElement("canvas");
  small.width = width;
  small.height = height;
  const ctx = small.getContext("2d", { willReadFrequently: true });
  if (!ctx) return null;
  ctx.drawImage(source, 0, 0, width, height);
  const { data } = ctx.getImageData(0, 0, width, height);
  const gray = new Uint8ClampedArray(width * height);
  for (let i = 0, p = 0; i < data.length; i += 4, p++) {
    gray[p] = 0.299 * data[i] + 0.587 * data[i + 1] + 0.114 * data[i + 2];
  }
  return measureGray(gray, width, height);
}

/**
 * Mede um quadro do vídeo ao vivo: só a parte visível com o zoom (centro), reduzida a ~320 px
 * para caber em poucos milissegundos a cada leitura.
 */
export function measureVideoFrame(
  video: HTMLVideoElement,
  zoom: number,
  scratch: HTMLCanvasElement,
): QualityReport | null {
  const vw = video.videoWidth;
  const vh = video.videoHeight;
  if (!vw || !vh || video.readyState < 2) return null;
  const z = Math.max(1, zoom || 1);
  const sw = vw / z;
  const sh = vh / z;
  const width = Math.max(3, Math.round(Math.min(320, sw)));
  const height = Math.max(3, Math.round((width * sh) / sw));
  scratch.width = width;
  scratch.height = height;
  const ctx = scratch.getContext("2d", { willReadFrequently: true });
  if (!ctx) return null;
  ctx.drawImage(video, (vw - sw) / 2, (vh - sh) / 2, sw, sh, 0, 0, width, height);
  const { data } = ctx.getImageData(0, 0, width, height);
  const gray = new Uint8ClampedArray(width * height);
  for (let i = 0, p = 0; i < data.length; i += 4, p++) {
    gray[p] = 0.299 * data[i] + 0.587 * data[i + 1] + 0.114 * data[i + 2];
  }
  return measureGray(gray, width, height);
}

/** Orientação mostrada sobre a câmera enquanto o profissional enquadra. */
export const LIVE_HINTS: Record<Exclude<ImageQuality, "UNCHECKED">, string> = {
  OK: "Foco e luz bons: pode capturar",
  BLURRED: "Fora de foco: ajuste o foco ou encoste o aparelho",
  DARK: "Escuro: aumente a luz do aparelho",
  GLARE: "Reflexo: incline um pouco ou reduza a luz",
};

/**
 * Estabiliza a leitura ao vivo: o status só muda depois de `confirmations` leituras iguais
 * seguidas, para o selo não piscar a cada tremida da mão.
 */
export function stabilize(
  current: ImageQuality | null,
  pending: { status: ImageQuality; count: number } | null,
  next: ImageQuality,
  confirmations = 2,
): { shown: ImageQuality | null; pending: { status: ImageQuality; count: number } | null } {
  if (next === current) return { shown: current, pending: null };
  const count = pending && pending.status === next ? pending.count + 1 : 1;
  if (count >= confirmations) return { shown: next, pending: null };
  return { shown: current, pending: { status: next, count } };
}
