import { useEffect, useState } from "react";
import { Download, FileText, Loader2, Play } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { useMessageMedia } from "../../hooks/useOmnichannel";
import type { MessageMedia } from "../../types/omnichannel.types";
import { formatFileSize, mediaKind } from "../../utils/media";

type Props = { conversationId: string; messageId: string; media: MessageMedia };

const PROBLEM = {
  PENDING: t("media.pending"),
  TOO_LARGE: t("media.tooLarge"),
  NO_SPACE: t("media.noSpace"),
  UNAVAILABLE: t("media.unavailable"),
};

function download(blob: Blob, name: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = name;
  link.click();
  URL.revokeObjectURL(url);
}

/** Arquivo dentro da mensagem. A imagem aparece sozinha; o resto só é carregado quando pedido. */
export function MessageAttachment({ conversationId, messageId, media }: Props) {
  const kind = mediaKind(media);
  const stored = media.status === "STORED";
  const [requested, setRequested] = useState(false);
  const content = useMessageMedia(
    conversationId,
    messageId,
    stored && (kind === "image" || requested),
  );
  const [url, setUrl] = useState<string | null>(null);
  const blob = content.data;
  useEffect(() => {
    if (!blob) return;
    const next = URL.createObjectURL(blob);
    setUrl(next);
    return () => URL.revokeObjectURL(next);
  }, [blob]);

  const name = media.fileName ?? t("media.file");
  if (media.status !== "STORED") {
    return <p className="mb-1 text-xs italic opacity-80">{PROBLEM[media.status]}</p>;
  }
  if (content.isError) {
    return (
      <Button
        type="button"
        variant="secondary"
        size="sm"
        className="mb-1"
        onClick={() => content.refetch()}
      >
        {t("media.retry")}
      </Button>
    );
  }
  if (kind === "image") {
    return url ? (
      <a href={url} target="_blank" rel="noreferrer" aria-label={t("media.openImage")}>
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img
          src={url}
          alt={media.fileName ?? t("media.image")}
          className="mb-1 max-h-72 rounded-lg object-contain"
        />
      </a>
    ) : (
      <div className="mb-1 flex h-32 w-48 items-center justify-center rounded-lg bg-background/30">
        <Loader2 className="h-4 w-4 animate-spin" aria-label={t("media.loading")} />
      </div>
    );
  }
  if (kind === "audio" && url) {
    return <audio src={url} controls autoPlay className="mb-1 max-w-full" />;
  }
  if (kind === "video" && url) {
    return <video src={url} controls autoPlay className="mb-1 max-h-72 rounded-lg" />;
  }

  const open = async () => {
    if (kind !== "file") {
      setRequested(true);
      return;
    }
    const file = blob ?? (await content.refetch()).data;
    if (file) download(file, name);
  };
  const Icon = kind === "file" ? FileText : Play;
  const label = {
    file: name,
    audio: t("media.playAudio"),
    video: t("media.playVideo"),
  }[kind];
  return (
    <Button
      type="button"
      variant="secondary"
      size="sm"
      className="mb-1 h-auto max-w-full justify-start py-2"
      disabled={content.isFetching}
      onClick={open}
    >
      {content.isFetching ? (
        <Loader2 className="h-4 w-4 shrink-0 animate-spin" />
      ) : (
        <Icon className="h-4 w-4 shrink-0" aria-hidden />
      )}
      <span className="truncate">{label}</span>
      {media.sizeBytes !== null && (
        <span className="shrink-0 text-xs font-normal opacity-70">
          {formatFileSize(media.sizeBytes)}
        </span>
      )}
      {kind === "file" && <Download className="h-3.5 w-3.5 shrink-0" aria-hidden />}
    </Button>
  );
}
