"use client";

import { t } from "@/i18n";
import Link from "next/link";
import { ExternalLink, Users, X } from "lucide-react";
import { Avatar, AvatarFallback, AvatarImage } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useCompanyId } from "@/features/identity/auth/hooks/useCompanyId";
import { TimelinePanel } from "@/features/masterdata/contacts/components/TimelinePanel";
import { useContact, useCustomer360 } from "@/features/masterdata/contacts/hooks/useContacts";
import type { Contact } from "@/features/masterdata/contacts/types/contact.types";
import type { ConversationDetail } from "../../types/omnichannel.types";
import { conversationTitle, initials } from "../../utils/inbox";

const HISTORY_LIMIT = 10;

type Props = {
  conversation: ConversationDetail;
  /** Sem ele, o botão de recolher não aparece (painel dentro de um Sheet). */
  onClose?: () => void;
};

/** "1990-05-20" → "20/05/1990", sem passar por fuso. */
function formatBirthDate(value: string | null): string | null {
  return value ? value.slice(0, 10).split("-").reverse().join("/") : null;
}

function contactFields(contact: Contact): [string, string | null][] {
  return [
    [t("panel.field.phone"), contact.phone],
    [t("panel.field.mobile"), contact.mobile],
    [t("panel.field.email"), contact.email],
    [t("panel.field.birthDate"), formatBirthDate(contact.birthDate)],
    [t("panel.field.city"), [contact.city, contact.state].filter(Boolean).join(" / ") || null],
    [t("panel.field.healthPlan"), contact.healthPlan],
    [t("panel.field.recordNumber"), contact.recordNumber],
    [t("panel.field.notes"), contact.notes],
  ];
}

/** Painel à direita da conversa: dados do contato vinculado e histórico dele. */
export function ContactPanel({ conversation, onClose }: Props) {
  const { can } = useAuthorization();
  const companyId = useCompanyId();
  const canRead = can("contact:read");
  const contactId = canRead ? conversation.contactId : null;
  const contact = useContact(companyId, contactId);
  const customer = useCustomer360(companyId, contactId);
  const title = conversationTitle(conversation);

  const message = conversation.isGroup
    ? t("panel.group")
    : !conversation.contactId
      ? t("panel.none")
      : !canRead
        ? t("panel.forbidden")
        : null;

  return (
    <aside aria-label={t("panel.contactData")} className="flex h-full min-h-0 flex-col">
      <div className="flex items-center justify-between border-b px-4 py-2.5">
        <h2 className="text-sm font-semibold">{t("panel.contact")}</h2>
        {onClose && (
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="h-8 w-8"
            aria-label={t("panel.close")}
            onClick={onClose}
          >
            <X className="h-4 w-4" />
          </Button>
        )}
      </div>
      <div className="min-h-0 flex-1 space-y-6 overflow-y-auto p-4">
        <div className="flex flex-col items-center gap-2 text-center">
          <Avatar className="h-16 w-16">
            {conversation.contactAvatarUrl && (
              <AvatarImage src={conversation.contactAvatarUrl} alt="" />
            )}
            <AvatarFallback className="bg-primary/10 text-lg font-semibold text-primary">
              {conversation.isGroup ? <Users className="h-6 w-6" /> : initials(title)}
            </AvatarFallback>
          </Avatar>
          <div>
            <p className="break-words font-semibold">{title}</p>
            {!conversation.isGroup && title !== conversation.externalPhone && (
              <p className="text-sm text-muted-foreground">{conversation.externalPhone}</p>
            )}
          </div>
          {contactId && (
            <Button asChild variant="outline" size="sm">
              <Link href={`/contacts/${contactId}`}>
                <ExternalLink className="h-4 w-4" />
                {t("panel.open")}
              </Link>
            </Button>
          )}
        </div>

        {message ? (
          <p className="text-center text-sm text-muted-foreground">{message}</p>
        ) : (
          <>
            <section aria-label={t("panel.data")}>
              {contact.isLoading ? (
                <Skeleton className="h-24 w-full" />
              ) : contact.data ? (
                <dl className="space-y-2 text-sm">
                  {contactFields(contact.data)
                    .filter(([, value]) => value)
                    .map(([label, value]) => (
                      <div key={label}>
                        <dt className="text-xs text-muted-foreground">{label}</dt>
                        <dd className="whitespace-pre-wrap break-words">{value}</dd>
                      </div>
                    ))}
                </dl>
              ) : (
                <p className="text-sm text-muted-foreground">{t("panel.dataError")}</p>
              )}
            </section>
            <section aria-label={t("panel.history")} className="space-y-3">
              <h3 className="text-sm font-semibold">{t("panel.history")}</h3>
              {customer.isLoading ? (
                <Skeleton className="h-32 w-full" />
              ) : customer.data ? (
                <TimelinePanel events={customer.data.timeline.slice(0, HISTORY_LIMIT)} />
              ) : (
                <p className="text-sm text-muted-foreground">{t("panel.historyError")}</p>
              )}
            </section>
          </>
        )}
      </div>
    </aside>
  );
}
