"use client";

import { useState } from "react";
import { FolderUp, UserRoundPlus } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { StorageService } from "@/features/masterdata/storage/services/storage.service";
import { PatientService } from "@/features/clinical/patients/services/patient.service";
import { useContacts } from "@/features/masterdata/contacts/hooks/useContacts";
import { ContactCombobox } from "@/features/sales/scheduling/components/ContactCombobox";

/**
 * Depois que o Léo analisou um arquivo: guardar em Arquivos (da empresa) e/ou
 * nos arquivos de um cliente. Nada é salvo sem o clique.
 */
export function AiFileSaveActions({ file }: { file: File }) {
  const companyId = useAuth().user?.companyId ?? null;
  const { can } = useAuthorization();
  const canContact = can("contact:update");
  const [saved, setSaved] = useState<{ storage?: boolean; contact?: string }>({});
  const [busy, setBusy] = useState(false);
  const [picking, setPicking] = useState(false);
  const [contactId, setContactId] = useState<string | undefined>();
  const { data: contacts = [] } = useContacts(picking ? companyId : null);

  if (!companyId) return null;

  const run = async (job: () => Promise<unknown>, done: () => void, ok: string) => {
    setBusy(true);
    try {
      await job();
      done();
      toast.success(ok);
    } catch {
      toast.error("Não foi possível salvar o arquivo.");
    } finally {
      setBusy(false);
    }
  };

  const contactName = (id: string) => {
    const c = contacts.find((contact) => contact.id === id);
    return (c && [c.firstName, c.lastName].filter(Boolean).join(" ")) || "cliente";
  };

  return (
    <div className="ml-9 flex flex-wrap gap-2" data-testid="ai-file-save">
      <Button
        size="sm"
        variant="outline"
        disabled={busy || saved.storage}
        onClick={() =>
          run(
            () => StorageService.upload(companyId, file),
            () => setSaved((s) => ({ ...s, storage: true })),
            `"${file.name}" salvo em Arquivos.`,
          )
        }
      >
        <FolderUp className="mr-1 h-4 w-4" />
        {saved.storage ? "Salvo em Arquivos" : "Salvar em Arquivos"}
      </Button>
      {canContact && (
        <Button
          size="sm"
          variant="outline"
          disabled={busy || !!saved.contact}
          onClick={() => setPicking(true)}
        >
          <UserRoundPlus className="mr-1 h-4 w-4" />
          {saved.contact ? `Salvo em ${saved.contact}` : "Salvar na ficha do cliente"}
        </Button>
      )}
      <Dialog open={picking} onOpenChange={setPicking}>
        <DialogContent className="sm:max-w-[420px]">
          <DialogHeader>
            <DialogTitle>Salvar &quot;{file.name}&quot; na ficha de</DialogTitle>
          </DialogHeader>
          <ContactCombobox
            contacts={contacts}
            value={contactId}
            onChange={setContactId}
            placeholder="Escolha o cliente"
          />
          <DialogFooter>
            <Button
              disabled={!contactId || busy}
              onClick={() =>
                contactId &&
                run(
                  () => PatientService.uploadFile(companyId, contactId, file),
                  () => {
                    setSaved((s) => ({ ...s, contact: contactName(contactId) }));
                    setPicking(false);
                  },
                  `"${file.name}" salvo na ficha de ${contactName(contactId)}.`,
                )
              }
            >
              Salvar
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
