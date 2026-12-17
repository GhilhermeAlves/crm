import { Paperclip, X } from "lucide-react";

/** Arquivo escolhido, antes de enviar. */
export function AiAttachmentChip({ file, onRemove }: { file: File | null; onRemove: () => void }) {
  if (!file) return null;
  return (
    <div className="mb-2 flex items-center gap-2 rounded-md border bg-muted/50 px-2 py-1 text-xs">
      <Paperclip className="h-3.5 w-3.5 shrink-0" />
      <span className="min-w-0 flex-1 truncate">{file.name}</span>
      <button
        type="button"
        aria-label="Remover arquivo"
        className="rounded p-0.5 hover:bg-muted"
        onClick={onRemove}
      >
        <X className="h-3.5 w-3.5" />
      </button>
    </div>
  );
}
