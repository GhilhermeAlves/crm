"use client";

import { useRef, useState } from "react";
import { FileText, Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { CompanyInvitationService } from "../service";
import type { DocumentReadResult } from "../types";

const DOCUMENT_LABEL: Record<DocumentReadResult["documentType"], string> = {
  CNPJ_CARD: "Cartão CNPJ lido",
  CNH: "CNH lida",
  CPF_RECEIPT: "Comprovante de CPF lido",
};

type HttpError = { response?: { data?: { message?: unknown } } };

function readError(error: unknown): string {
  const response = (error as HttpError)?.response;
  if (!response) return "Não foi possível falar com o servidor. Tente novamente.";
  const message = response.data?.message;
  return typeof message === "string" && message.trim()
    ? message
    : "Não foi possível ler o documento. Preencha os campos à mão.";
}

function successMessage(result: DocumentReadResult): string {
  const filled = Object.values(result.company ?? {}).filter((v) => v?.trim()).length;
  const label = DOCUMENT_LABEL[result.documentType] ?? "Documento lido";
  const tail =
    result.documentType === "CNPJ_CARD"
      ? "Confira antes de criar o convite."
      : "Digite o CEP para completar o endereço.";
  return `${label}: ${filled} ${filled === 1 ? "campo preenchido" : "campos preenchidos"}. ${tail}`;
}

/**
 * Lê o cartão CNPJ, a CNH ou o comprovante de CPF em PDF e devolve os campos
 * para o modal de convite. A leitura é feita pelo próprio sistema, sem IA, e
 * o arquivo não é guardado.
 */
export function CompanyDocumentButton({
  onRead,
}: {
  onRead: (result: DocumentReadResult) => void;
}) {
  const input = useRef<HTMLInputElement>(null);
  const [reading, setReading] = useState(false);
  const [message, setMessage] = useState<{ error: boolean; text: string } | null>(null);

  async function handle(file: File | undefined) {
    if (!file) return;
    setReading(true);
    setMessage(null);
    try {
      const result = await CompanyInvitationService.readDocument(file);
      onRead(result);
      setMessage({ error: false, text: successMessage(result) });
    } catch (err) {
      setMessage({ error: true, text: readError(err) });
    } finally {
      setReading(false);
      if (input.current) input.current.value = "";
    }
  }

  return (
    <div className="space-y-2">
      <input
        ref={input}
        type="file"
        accept="application/pdf,.pdf"
        className="hidden"
        aria-label="Documento em PDF"
        onChange={(e) => void handle(e.target.files?.[0])}
      />
      <Button
        type="button"
        variant="outline"
        onClick={() => input.current?.click()}
        disabled={reading}
      >
        {reading ? (
          <Loader2 className="mr-1 h-4 w-4 animate-spin" />
        ) : (
          <FileText className="mr-1 h-4 w-4" />
        )}
        {reading ? "Lendo documento..." : "Ler documento (PDF)"}
      </Button>
      <p className="text-xs text-muted-foreground">
        Cartão CNPJ, CNH ou comprovante de CPF em PDF. O sistema preenche os campos; o arquivo não é
        guardado.
      </p>
      {message && (
        <p
          role={message.error ? "alert" : "status"}
          className={message.error ? "text-sm text-destructive" : "text-sm text-crm-success"}
        >
          {message.text}
        </p>
      )}
    </div>
  );
}
