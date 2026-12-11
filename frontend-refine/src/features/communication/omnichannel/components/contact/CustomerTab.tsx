import { t } from "@/i18n";
import { ContactTags } from "@/features/masterdata/contacts/components/ContactTags";
import { TimelinePanel } from "@/features/masterdata/contacts/components/TimelinePanel";
import {
  useContact,
  useContactProfile,
  useCustomer360,
} from "@/features/masterdata/contacts/hooks/useContacts";
import { CONSENT_LABELS } from "@/features/masterdata/contacts/components/RelationshipCard";
import type { Contact } from "@/features/masterdata/contacts/types/contact.types";
import { PanelState } from "./PanelState";

const HISTORY_LIMIT = 10;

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
    [t("panel.field.referralSource"), contact.referralSource],
    [t("panel.field.healthPlan"), contact.healthPlan],
    [t("panel.field.recordNumber"), contact.recordNumber],
    [t("panel.field.notes"), contact.notes],
  ];
}

export function CustomerTab({ companyId, contactId }: { companyId: string; contactId: string }) {
  const contact = useContact(companyId, contactId);
  const customer = useCustomer360(companyId, contactId);
  const profile = useContactProfile(companyId, contactId).data;
  const work: [string, string | null][] = profile
    ? [
        [t("profile.company"), profile.companyName],
        [t("profile.jobTitle"), profile.jobTitle],
      ]
    : [];
  return (
    <div className="space-y-6">
      <ContactTags companyId={companyId} contactId={contactId} />
      <section aria-label={t("panel.data")}>
        <PanelState query={contact}>
          {contact.data && (
            <dl className="space-y-2 text-sm">
              {[...work, ...contactFields(contact.data)]
                .filter(([, value]) => value)
                .map(([label, value]) => (
                  <div key={label}>
                    <dt className="text-xs text-muted-foreground">{label}</dt>
                    <dd className="whitespace-pre-wrap break-words">{value}</dd>
                  </div>
                ))}
            </dl>
          )}
          {profile && (
            <p className="mt-3 flex items-center gap-2 text-xs">
              <span className="text-muted-foreground">{t("profile.consent")}:</span>
              <span
                className={
                  profile.consent === "DENIED"
                    ? "font-medium text-destructive"
                    : profile.consent === "GRANTED"
                      ? "font-medium text-emerald-600 dark:text-emerald-400"
                      : "text-muted-foreground"
                }
              >
                {CONSENT_LABELS[profile.consent]}
              </span>
            </p>
          )}
        </PanelState>
      </section>
      <section aria-label={t("panel.history")} className="space-y-3">
        <h3 className="text-sm font-semibold">{t("panel.history")}</h3>
        <PanelState query={customer}>
          {customer.data && (
            <TimelinePanel events={customer.data.timeline.slice(0, HISTORY_LIMIT)} />
          )}
        </PanelState>
      </section>
    </div>
  );
}
