"use client";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useUpdateContact } from "../hooks/useContacts";

const formatDay = (iso: string): string =>
  new Intl.DateTimeFormat("pt-BR", { day: "2-digit", month: "2-digit" }).format(new Date(iso));

/** Selo "Não recebe e-mails desde DD/MM" com a opção de voltar a receber. */
export function EmailOptOutNotice({
  companyId,
  contactId,
  emailOptOutAt,
}: {
  companyId: string | null;
  contactId: string;
  emailOptOutAt?: string | null;
}) {
  const { can } = useAuthorization();
  const update = useUpdateContact(companyId);
  if (!emailOptOutAt) return null;

  return (
    <div className="flex items-center gap-2 text-xs text-muted-foreground">
      <Badge variant="outline">Não recebe e-mails desde {formatDay(emailOptOutAt)}</Badge>
      {can("contact:update") && (
        <Button
          variant="link"
          size="sm"
          disabled={update.isPending}
          onClick={() => update.mutate({ id: contactId, data: { emailOptIn: true } })}
        >
          Voltar a receber
        </Button>
      )}
    </div>
  );
}
