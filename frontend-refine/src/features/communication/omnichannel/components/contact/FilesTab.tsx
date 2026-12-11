import { useRef } from "react";
import { Download, Upload } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import {
  useContactFiles,
  useRequestFileDownload,
  useUploadContactFile,
} from "@/features/clinical/patients/hooks/usePatient";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { formatBytes } from "@/features/masterdata/storage/types/storage.types";
import { formatEventDate } from "../../utils/messageDates";
import { PanelState } from "./PanelState";

export function FilesTab({ companyId, contactId }: { companyId: string; contactId: string }) {
  const { can } = useAuthorization();
  const files = useContactFiles(companyId, contactId);
  const upload = useUploadContactFile(companyId, contactId);
  // O link para baixar chega no sino de notificações.
  const download = useRequestFileDownload(companyId, contactId);
  const input = useRef<HTMLInputElement>(null);
  return (
    <div className="space-y-3">
      {can("contact:update") && (
        <>
          <input
            ref={input}
            type="file"
            multiple
            className="hidden"
            aria-label={t("panel.files.send")}
            onChange={(e) => {
              Array.from(e.target.files ?? []).forEach((file) => upload.mutate(file));
              e.target.value = "";
            }}
          />
          <Button
            type="button"
            size="sm"
            className="w-full"
            disabled={upload.isPending}
            onClick={() => input.current?.click()}
          >
            <Upload className="h-4 w-4" />
            {t("panel.files.send")}
          </Button>
        </>
      )}
      <PanelState query={files}>
        {!files.data?.length ? (
          <p className="text-center text-sm text-muted-foreground">{t("panel.files.empty")}</p>
        ) : (
          <ul className="divide-y">
            {files.data.map((file) => (
              <li key={file.id} className="flex items-center gap-2 py-2">
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium" title={file.fileName}>
                    {file.fileName}
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {formatBytes(file.sizeBytes)} · {formatEventDate(file.createdAt)}
                  </p>
                </div>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="h-8 w-8 shrink-0"
                  aria-label={t("panel.files.download", { name: file.fileName })}
                  disabled={download.isPending}
                  onClick={() => download.mutate(file.id)}
                >
                  <Download className="h-4 w-4" />
                </Button>
              </li>
            ))}
          </ul>
        )}
      </PanelState>
    </div>
  );
}
