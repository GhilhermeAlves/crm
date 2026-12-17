"use client";

import { useEffect, useRef, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useChannels } from "@/features/communication/omnichannel/hooks/useOmnichannel";
import type { Channel } from "@/features/communication/omnichannel/types/omnichannel.types";
import { PublicationService } from "@/features/automation/publications/services/publication.service";
import {
  useCreatePublication,
  usePublication,
  useUpdatePublication,
} from "@/features/automation/publications/hooks/usePublications";
import type {
  PublicationMedia,
  PublicationType,
} from "@/features/automation/publications/types/publication.types";
import { PageTitle } from "@/components/common/PageTitle";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Badge } from "@/components/ui/badge";
import { Checkbox } from "@/components/ui/checkbox";
import { DateInput } from "@/components/ui/date-input";
import { toast } from "sonner";
import { ROUTES } from "@/lib/constants";
import { ArrowLeft, ImagePlus, Video, X } from "lucide-react";

const LIMITS = {
  POST: {
    caption: 2200,
    maxImages: 10,
    imageMax: 8 * 1024 * 1024,
    videoMax: 16 * 1024 * 1024,
    maxVideos: 1,
    maxVideoSeconds: null,
  },
  REELS: {
    caption: 2200,
    maxImages: 0,
    imageMax: 8 * 1024 * 1024,
    videoMax: 16 * 1024 * 1024,
    maxVideos: 1,
    maxVideoSeconds: 15 * 60,
    minVideoSeconds: 3,
  },
  STORIES: {
    caption: 0,
    maxImages: 1,
    imageMax: 8 * 1024 * 1024,
    videoMax: 16 * 1024 * 1024,
    maxVideos: 1,
    maxVideoSeconds: 60,
  },
} as const;

function readMediaMeta(
  file: File,
): Promise<{ width?: number; height?: number; durationSeconds?: number }> {
  return new Promise((resolve) => {
    if (file.type.startsWith("image/")) {
      const img = new Image();
      img.onload = () => {
        resolve({ width: img.naturalWidth, height: img.naturalHeight });
        URL.revokeObjectURL(img.src);
      };
      img.onerror = () => resolve({});
      img.src = URL.createObjectURL(file);
    } else if (file.type.startsWith("video/")) {
      const v = document.createElement("video");
      v.preload = "metadata";
      v.onloadedmetadata = () => {
        resolve({
          width: v.videoWidth,
          height: v.videoHeight,
          durationSeconds: Math.round(v.duration || 0),
        });
        URL.revokeObjectURL(v.src);
      };
      v.onerror = () => resolve({});
      v.src = URL.createObjectURL(file);
    } else resolve({});
  });
}

export default function NewPublicationPage() {
  const router = useRouter();
  const search = useSearchParams();
  const id = search.get("id") || "";
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const { data: channels = [] } = useChannels();
  const { data: existing } = usePublication(companyId, id);
  const create = useCreatePublication(companyId);
  const update = useUpdatePublication(companyId);

  const [title, setTitle] = useState("");
  const [caption, setCaption] = useState("");
  const [type, setType] = useState<PublicationType>("POST");
  const [scheduledAt, setScheduledAt] = useState("");
  const [selectedChannels, setSelectedChannels] = useState<string[]>([]);
  const [media, setMedia] = useState<PublicationMedia[]>([]);
  const [busy, setBusy] = useState(false);
  const [dirty, setDirty] = useState(false);
  const fileRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!existing) return;
    setTitle(existing.title || "");
    setCaption(existing.caption || "");
    setType(existing.type);
    setScheduledAt(existing.scheduledAt ? existing.scheduledAt.slice(0, 16) : "");
    setSelectedChannels(existing.targets.map((t) => t.channelId));
    setMedia(existing.media || []);
    setDirty(false);
  }, [existing]);

  const metaChannels = (channels || []).filter((c: Channel) => {
    const t = String(c.type).toUpperCase();
    const p = String(c.provider).toUpperCase();
    return (
      (t === "INSTAGRAM" || t === "FACEBOOK") &&
      (p.includes("META") ||
        p.includes("FACEBOOK") ||
        p.includes("INSTAGRAM") ||
        p === "SIMULATED") &&
      String(c.status).toUpperCase() === "ACTIVE"
    );
  });

  const limits = LIMITS[type];
  const captionMax = limits.caption;

  function markDirty() {
    if (!dirty) setDirty(true);
  }

  function validateForPublish(
    targetType: PublicationType,
    currentMedia: PublicationMedia[],
    currentCaption: string,
    channelIds: string[],
    when?: string,
  ) {
    const l = LIMITS[targetType];
    if (channelIds.length === 0) return "Selecione ao menos um canal.";
    if (currentMedia.length === 0) return "Adicione mídia para publicar.";
    const images = currentMedia.filter((m) => m.kind === "IMAGE");
    const videos = currentMedia.filter((m) => m.kind === "VIDEO");
    if (targetType === "POST") {
      if (videos.length > 1) return "Post aceita no máximo 1 vídeo.";
      if (videos.length === 1 && images.length > 0)
        return "Post com vídeo deve conter apenas 1 vídeo.";
      if (images.length > l.maxImages) return "Post aceita no máximo 10 imagens.";
      if (currentCaption.length > l.caption) return "Legenda deve ter no máximo 2.200 caracteres.";
    }
    if (targetType === "REELS") {
      if (videos.length !== 1 || images.length > 0) return "Reels exige 1 vídeo vertical.";
      const v = videos[0];
      if ((v.durationSeconds ?? 0) < 3 || (v.durationSeconds ?? 0) > 15 * 60)
        return "Reels deve ter duração entre 3s e 15min.";
      if (v.width && v.height && v.height <= v.width) return "Reels deve ser vertical (9:16).";
      if (currentCaption.length > l.caption) return "Legenda deve ter no máximo 2.200 caracteres.";
    }
    if (targetType === "STORIES") {
      if (currentMedia.length !== 1) return "Stories aceita apenas 1 mídia.";
      if (videos.length === 1 && (videos[0].durationSeconds ?? 0) > 60)
        return "Stories em vídeo deve ter no máximo 60s.";
      if (currentCaption.trim()) return "Stories não aceita legenda.";
    }
    if (when && new Date(when) <= new Date()) return "A data de agendamento deve ser futura.";
    return null;
  }

  async function onFiles(files: FileList | null) {
    if (!files || !companyId) return;
    setBusy(true);
    try {
      const next: PublicationMedia[] = [...media];
      for (const file of Array.from(files)) {
        const meta = await readMediaMeta(file);
        // client-side guardrails
        if (file.type.startsWith("image/") && file.size > 8 * 1024 * 1024) {
          toast.error(`${file.name}: imagem deve ter no máximo 8 MB.`);
          continue;
        }
        if (file.type.startsWith("video/") && file.size > 16 * 1024 * 1024) {
          toast.error(`${file.name}: vídeo deve ter no máximo 16 MB.`);
          continue;
        }
        if (type === "REELS") {
          if (!file.type.startsWith("video/")) {
            toast.error("Reels aceita apenas vídeo.");
            continue;
          }
          if ((meta.durationSeconds ?? 0) < 3 || (meta.durationSeconds ?? 0) > 15 * 60) {
            toast.error("Reels deve ter duração entre 3s e 15min.");
            continue;
          }
          if ((meta.width ?? 0) >= (meta.height ?? 1)) {
            toast.error("Reels deve ser vertical (9:16).");
            continue;
          }
          if (next.some((m) => m.kind === "VIDEO")) {
            toast.error("Reels aceita apenas 1 vídeo.");
            continue;
          }
        }
        if (type === "STORIES") {
          if (next.length >= 1) {
            toast.error("Stories aceita apenas 1 mídia.");
            continue;
          }
          if (file.type.startsWith("video/") && (meta.durationSeconds ?? 0) > 60) {
            toast.error("Stories em vídeo deve ter no máximo 60s.");
            continue;
          }
        }
        if (type === "POST") {
          const hasVideo = next.some((m) => m.kind === "VIDEO") || file.type.startsWith("video/");
          const imgs =
            next.filter((m) => m.kind === "IMAGE").length +
            (file.type.startsWith("image/") ? 1 : 0);
          const vids =
            next.filter((m) => m.kind === "VIDEO").length +
            (file.type.startsWith("video/") ? 1 : 0);
          if (vids > 1) {
            toast.error("Post aceita no máximo 1 vídeo.");
            continue;
          }
          if (vids === 1 && imgs > 0) {
            toast.error("Post com vídeo deve conter apenas 1 vídeo.");
            continue;
          }
          if (imgs > 10) {
            toast.error("Post aceita no máximo 10 imagens.");
            continue;
          }
        }
        const uploaded = await PublicationService.uploadMedia(companyId, file, {
          ...meta,
          publicationId: id || undefined,
        });
        next.push(uploaded);
      }
      setMedia(next);
      markDirty();
    } catch (e: unknown) {
      const msg =
        typeof e === "object" && e !== null && "response" in e
          ? (e as { response?: { data?: { message?: string } } }).response?.data?.message
          : undefined;
      toast.error(msg || "Falha ao enviar mídia.");
    } finally {
      setBusy(false);
      if (fileRef.current) fileRef.current.value = "";
    }
  }

  async function submit(publishNow: boolean) {
    if (!companyId) return;
    const payload = {
      title: title || null,
      caption: type === "STORIES" ? null : caption,
      type,
      timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
      scheduledAt: !publishNow && scheduledAt ? `${scheduledAt.slice(0, 16)}:00` : null,
      publishNow,
      channelIds: selectedChannels,
      mediaIds: media.map((m) => m.id),
    };
    if (publishNow || payload.scheduledAt) {
      const err = validateForPublish(
        type,
        media,
        caption,
        selectedChannels,
        payload.scheduledAt || undefined,
      );
      if (err) {
        toast.error(err);
        return;
      }
    }
    try {
      if (id) await update.mutateAsync({ id, data: payload });
      else await create.mutateAsync(payload);
      setDirty(false);
      router.push(ROUTES.PUBLICATIONS);
    } catch {
      /* handled */
    }
  }

  const previewMedia = media[0];

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <Button
            variant="ghost"
            size="icon"
            onClick={() => router.push(ROUTES.PUBLICATIONS)}
            aria-label="Voltar"
          >
            <ArrowLeft className="h-4 w-4" />
          </Button>
          <div>
            <PageTitle>{id ? "Editar publicação" : "Nova publicação"}</PageTitle>
            <p className="mt-1 text-sm text-muted-foreground">
              Crie posts, reels e stories para Instagram e Facebook.
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          {dirty && (
            <Badge variant="outline" className="border-amber-300 text-amber-600">
              Alterações ainda não salvas
            </Badge>
          )}
          <Button
            variant="outline"
            onClick={() => submit(false)}
            disabled={busy || create.isPending || update.isPending}
          >
            Salvar rascunho
          </Button>
          <Button
            onClick={() => submit(true)}
            disabled={busy || create.isPending || update.isPending}
          >
            Publicar agora
          </Button>
        </div>
      </div>

      <p role="status" className="rounded-md border bg-muted/50 p-3 text-sm text-muted-foreground">
        A publicação automática no Instagram e no Facebook ainda não está disponível. Por enquanto,
        salve como rascunho.
      </p>

      <div className="grid gap-6 xl:grid-cols-[1fr_420px]">
        <div className="space-y-6">
          <Card>
            <CardHeader>
              <CardTitle>Canais</CardTitle>
            </CardHeader>
            <CardContent className="space-y-3">
              {metaChannels.length === 0 ? (
                <div className="text-sm text-muted-foreground">
                  Nenhuma conta conectada.{" "}
                  <button
                    className="text-primary underline"
                    onClick={() => router.push(ROUTES.CHANNELS)}
                  >
                    Conectar canais
                  </button>
                </div>
              ) : (
                metaChannels.map((c: Channel) => (
                  <label
                    key={c.id}
                    className="flex cursor-pointer items-center gap-3 rounded-md border p-3"
                  >
                    <Checkbox
                      checked={selectedChannels.includes(c.id)}
                      onCheckedChange={(v) => {
                        markDirty();
                        setSelectedChannels((prev) =>
                          v ? [...prev, c.id] : prev.filter((x) => x !== c.id),
                        );
                      }}
                    />
                    <div>
                      <div className="text-sm font-medium">{c.name}</div>
                      <div className="text-xs text-muted-foreground">
                        {c.type} · {c.provider}
                      </div>
                    </div>
                  </label>
                ))
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Conteúdo</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <Tabs
                value={type}
                onValueChange={(v) => {
                  const nt = v as PublicationType;
                  setType(nt);
                  markDirty();
                  if (nt === "STORIES") setCaption("");
                }}
              >
                <TabsList>
                  <TabsTrigger value="POST">Post</TabsTrigger>
                  <TabsTrigger value="REELS">Reels</TabsTrigger>
                  <TabsTrigger value="STORIES">Stories</TabsTrigger>
                </TabsList>
              </Tabs>
              <div className="space-y-2">
                <Label htmlFor="title">Título interno</Label>
                <Input
                  id="title"
                  value={title}
                  onChange={(e) => {
                    setTitle(e.target.value);
                    markDirty();
                  }}
                  placeholder="Ex.: Promoção de abril"
                />
              </div>
              <div className="space-y-2">
                <div className="flex items-center justify-between">
                  <Label htmlFor="caption">Legenda</Label>
                  <span className="text-xs text-muted-foreground">
                    {type === "STORIES"
                      ? "Stories não aceita legenda"
                      : `${caption.length}/${captionMax}`}
                  </span>
                </div>
                <Textarea
                  id="caption"
                  value={caption}
                  onChange={(e) => {
                    setCaption(e.target.value);
                    markDirty();
                  }}
                  placeholder={
                    type === "STORIES" ? "Sem legenda para Stories" : "Escreva a legenda..."
                  }
                  disabled={type === "STORIES"}
                  rows={5}
                  maxLength={captionMax || undefined}
                />
              </div>
              <div className="space-y-2">
                <Label>Mídia</Label>
                <div className="flex flex-wrap gap-3">
                  {media.map((m) => (
                    <div
                      key={m.id}
                      className="relative h-24 w-24 overflow-hidden rounded-md border bg-muted"
                    >
                      {m.kind === "IMAGE" ? (
                        <>
                          {/* eslint-disable-next-line @next/next/no-img-element */}
                          <img
                            src={m.url}
                            alt={m.fileName}
                            className="h-full w-full object-cover"
                          />
                        </>
                      ) : (
                        <div className="flex h-full w-full items-center justify-center">
                          <Video className="h-6 w-6 text-muted-foreground" />
                        </div>
                      )}
                      <button
                        type="button"
                        className="absolute right-1 top-1 rounded-full bg-background/90 p-1"
                        onClick={() => {
                          setMedia((prev) => prev.filter((x) => x.id !== m.id));
                          markDirty();
                        }}
                        aria-label="Remover mídia"
                      >
                        <X className="h-3 w-3" />
                      </button>
                    </div>
                  ))}
                  <button
                    type="button"
                    onClick={() => fileRef.current?.click()}
                    className="flex h-24 w-24 flex-col items-center justify-center rounded-md border border-dashed text-muted-foreground hover:bg-muted/50"
                  >
                    <ImagePlus className="h-5 w-5" />
                    <span className="mt-1 text-[11px]">Adicionar</span>
                  </button>
                </div>
                <input
                  ref={fileRef}
                  type="file"
                  className="hidden"
                  multiple={type === "POST"}
                  accept="image/jpeg,image/png,video/mp4,video/quicktime"
                  onChange={(e) => onFiles(e.target.files)}
                />
                <p className="text-xs text-muted-foreground">
                  {type === "POST" &&
                    "Post: até 10 imagens (JPEG/PNG, 8 MB) ou 1 vídeo (MP4/MOV, 16 MB)."}
                  {type === "REELS" && "Reels: 1 vídeo vertical 9:16 (MP4/MOV, 16 MB), 3s a 15min."}
                  {type === "STORIES" &&
                    "Stories: 1 imagem (JPEG/PNG, 8 MB) ou 1 vídeo (MP4/MOV, 16 MB, até 60s). Sem legenda."}
                </p>
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Agendamento</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2">
              <Label htmlFor="scheduledAt">Data e hora (opcional)</Label>
              <DateInput
                id="scheduledAt"
                type="datetime-local"
                value={scheduledAt}
                onChange={(e) => {
                  setScheduledAt(e.target.value);
                  markDirty();
                }}
              />
              <p className="text-xs text-muted-foreground">
                Deixe em branco para salvar como rascunho, ou preencha para agendar.
              </p>
            </CardContent>
          </Card>
        </div>

        <div className="space-y-4">
          <Card className="sticky top-6">
            <CardHeader>
              <CardTitle>Prévia</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="mx-auto max-w-[320px] overflow-hidden rounded-[28px] border bg-background shadow-sm">
                <div className="border-b px-4 py-3">
                  <div className="flex items-center gap-2">
                    <div className="h-8 w-8 rounded-full bg-muted" />
                    <div>
                      <p className="text-sm font-medium">
                        {metaChannels.find((c: Channel) => selectedChannels.includes(c.id))?.name ||
                          "Sua conta"}
                      </p>
                      <p className="text-[11px] text-muted-foreground">
                        {type === "POST" ? "Post" : type === "REELS" ? "Reels" : "Story"}
                      </p>
                    </div>
                  </div>
                </div>
                <div className="flex aspect-[4/5] items-center justify-center overflow-hidden bg-muted">
                  {previewMedia ? (
                    previewMedia.kind === "IMAGE" ? (
                      <img
                        src={previewMedia.url}
                        alt="Prévia"
                        className="h-full w-full object-cover"
                      />
                    ) : (
                      <video
                        src={previewMedia.url}
                        className="h-full w-full object-cover"
                        controls
                      />
                    )
                  ) : (
                    <div className="p-6 text-center text-sm text-muted-foreground">
                      Adicione mídia para ver a prévia
                    </div>
                  )}
                </div>
                <div className="space-y-2 p-4">
                  <p className="whitespace-pre-wrap break-words text-sm">
                    {type === "STORIES" ? (
                      <span className="text-muted-foreground">Stories não exibem legenda.</span>
                    ) : (
                      caption || (
                        <span className="text-muted-foreground">
                          A legenda aparecerá aqui em tempo real.
                        </span>
                      )
                    )}
                  </p>
                  {selectedChannels.length > 0 && (
                    <div className="flex flex-wrap gap-1">
                      {selectedChannels.map((id) => {
                        const c = metaChannels.find((x: Channel) => x.id === id);
                        return c ? (
                          <Badge key={id} variant="secondary">
                            {c.type}
                          </Badge>
                        ) : null;
                      })}
                    </div>
                  )}
                </div>
              </div>
            </CardContent>
          </Card>
        </div>
      </div>
    </div>
  );
}
