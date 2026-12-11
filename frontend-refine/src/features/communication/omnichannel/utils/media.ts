import type { Message, MessageMedia } from "../types/omnichannel.types";

export const ATTACH_ACCEPT =
  ".jpg,.jpeg,.png,.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.mp3,.m4a,.aac,.ogg,.mp4";
/** Mesmo limite do servidor, que confere de novo (para imagem, 5 MB). */
export const ATTACH_MAX_BYTES = 15 * 1024 * 1024;

export type MediaKind = "image" | "audio" | "video" | "file";

export function mediaKind(media: MessageMedia): MediaKind {
  const mime = media.mimeType?.toLowerCase() ?? "";
  // Só o que o servidor entrega para abrir na tela; HEIC e SVG, por exemplo, são baixados.
  if (/^image\/(jpeg|png|webp|gif)/.test(mime)) return "image";
  if (/^audio\/(mpeg|mp4|aac|ogg)/.test(mime)) return "audio";
  return /^video\/mp4/.test(mime) ? "video" : "file";
}

/** Sem legenda, o texto da mensagem é só um rótulo do arquivo, que já está à vista. */
export function isMediaLabel(message: Pick<Message, "body" | "media">): boolean {
  if (message.media?.status !== "STORED") return false;
  return (
    /^\[\w+\]$/.test(message.body) ||
    ["🖼️ Imagem", "🎤 Áudio"].includes(message.body) ||
    message.body === `📎 ${message.media.fileName}`
  );
}

export function formatFileSize(bytes: number): string {
  return bytes < 1024 * 1024
    ? `${Math.max(1, Math.round(bytes / 1024))} KB`
    : `${(bytes / 1024 / 1024).toLocaleString("pt-BR", { maximumFractionDigits: 1 })} MB`;
}
