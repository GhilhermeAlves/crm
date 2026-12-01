"use client";

import { useEffect, useId, useMemo, useState } from "react";
import { Loader2, Upload, X } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import type { ImageQuality } from "../types/trichology.types";

export const ACCEPTED_IMAGE_TYPES = ["image/jpeg", "image/png", "image/webp"];
export const MAX_IMAGE_BYTES = 15 * 1024 * 1024;

export type ImportRegion = { code: string; label: string; magnifications: string[] };

type ImportInput = {
  file: Blob;
  fileName: string;
  regionCode: string;
  magnification?: string;
  qualityStatus: ImageQuality;
};

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  regions: ImportRegion[];
  onImport: (input: ImportInput) => Promise<unknown>;
};

const NO_MAGNIFICATION = "__none__";

/** Separa os arquivos aceitos dos recusados (tipo ou tamanho), com o motivo. */
export function splitImageFiles(files: File[]): { accepted: File[]; rejected: string[] } {
  const accepted: File[] = [];
  const rejected: string[] = [];
  for (const f of files) {
    if (!ACCEPTED_IMAGE_TYPES.includes(f.type)) {
      rejected.push(`${f.name}: use JPG, PNG ou WEBP`);
    } else if (f.size > MAX_IMAGE_BYTES) {
      rejected.push(`${f.name}: maior que 15 MB`);
    } else {
      accepted.push(f);
    }
  }
  return { accepted, rejected };
}

/**
 * Importa imagens de tricoscopia já feitas (dermatoscópio, outro aparelho ou arquivo).
 * Cada imagem entra no exame pela mesma rota da câmera, e a IA a analisa assim que é salva.
 */
export function ImportImagesDialog({ open, onOpenChange, regions, onImport }: Props) {
  const uid = useId();
  const [files, setFiles] = useState<File[]>([]);
  const [regionCode, setRegionCode] = useState("");
  const [magnification, setMagnification] = useState(NO_MAGNIFICATION);
  const [sending, setSending] = useState(false);
  const [done, setDone] = useState(0);

  const region = regions.find((r) => r.code === regionCode);
  const previews = useMemo(() => files.map((f) => URL.createObjectURL(f)), [files]);
  useEffect(() => () => previews.forEach((u) => URL.revokeObjectURL(u)), [previews]);

  const reset = () => {
    setFiles([]);
    setRegionCode("");
    setMagnification(NO_MAGNIFICATION);
    setDone(0);
  };

  const pick = (list: FileList | null) => {
    const { accepted, rejected } = splitImageFiles(Array.from(list ?? []));
    rejected.forEach((r) => toast.error(r));
    setFiles((cur) => [...cur, ...accepted]);
  };

  const send = async () => {
    if (!regionCode || files.length === 0) return;
    setSending(true);
    setDone(0);
    let ok = 0;
    for (const file of files) {
      try {
        await onImport({
          file,
          fileName: file.name,
          regionCode,
          magnification: magnification === NO_MAGNIFICATION ? undefined : magnification,
          qualityStatus: "UNCHECKED",
        });
        ok++;
        setDone(ok);
      } catch {
        // o hook já mostra o erro; segue com as demais
      }
    }
    setSending(false);
    if (ok === files.length) {
      toast.success(
        ok === 1
          ? "Imagem importada. A IA está analisando."
          : `${ok} imagens importadas. A IA está analisando.`,
      );
      reset();
      onOpenChange(false);
    } else {
      setFiles((cur) => cur.slice(ok));
    }
  };

  return (
    <Dialog
      open={open}
      onOpenChange={(v) => {
        if (sending) return;
        if (!v) reset();
        onOpenChange(v);
      }}
    >
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>Importar imagens de tricoscopia</DialogTitle>
          <DialogDescription>
            Envie imagens do dermatoscópio ou de outro aparelho. Assim que cada uma entra no exame,
            a IA descreve o couro cabeludo e aponta achados para você revisar.
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-4">
          <div className="space-y-1">
            <Label htmlFor={`${uid}-files`}>Imagens (JPG, PNG ou WEBP, até 15 MB)</Label>
            <Input
              id={`${uid}-files`}
              type="file"
              multiple
              accept={ACCEPTED_IMAGE_TYPES.join(",")}
              disabled={sending}
              onChange={(e) => {
                pick(e.target.files);
                e.target.value = "";
              }}
            />
          </div>

          {files.length > 0 && (
            <div className="grid grid-cols-3 gap-2">
              {files.map((f, i) => (
                <div key={`${f.name}-${i}`} className="relative overflow-hidden rounded border">
                  {/* eslint-disable-next-line @next/next/no-img-element -- prévia local (blob) */}
                  <img
                    src={previews[i]}
                    alt={f.name}
                    className="aspect-square w-full object-cover"
                  />
                  {!sending && (
                    <button
                      type="button"
                      aria-label={`Remover ${f.name}`}
                      className="absolute right-1 top-1 rounded-full bg-background/90 p-0.5"
                      onClick={() => setFiles((cur) => cur.filter((_, j) => j !== i))}
                    >
                      <X className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
              ))}
            </div>
          )}

          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1">
              <Label htmlFor={`${uid}-region`}>Região do couro cabeludo</Label>
              <Select
                value={regionCode}
                onValueChange={(v) => {
                  setRegionCode(v);
                  setMagnification(NO_MAGNIFICATION);
                }}
                disabled={sending}
              >
                <SelectTrigger id={`${uid}-region`}>
                  <SelectValue placeholder="Escolha a região" />
                </SelectTrigger>
                <SelectContent>
                  {regions.map((r) => (
                    <SelectItem key={r.code} value={r.code}>
                      {r.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <Label htmlFor={`${uid}-mag`}>Aumento</Label>
              <Select value={magnification} onValueChange={setMagnification} disabled={sending}>
                <SelectTrigger id={`${uid}-mag`}>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value={NO_MAGNIFICATION}>Não informado</SelectItem>
                  {(region?.magnifications ?? []).map((m) => (
                    <SelectItem key={m} value={m}>
                      {m}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
        </div>

        <DialogFooter>
          <Button
            type="button"
            variant="outline"
            disabled={sending}
            onClick={() => {
              reset();
              onOpenChange(false);
            }}
          >
            Cancelar
          </Button>
          <Button
            type="button"
            onClick={send}
            disabled={sending || !regionCode || files.length === 0}
          >
            {sending ? (
              <>
                <Loader2 className="mr-2 h-4 w-4 animate-spin" /> Enviando {done + 1} de{" "}
                {files.length}…
              </>
            ) : (
              <>
                <Upload className="mr-2 h-4 w-4" /> Importar{" "}
                {files.length > 0 ? `(${files.length})` : ""}
              </>
            )}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
