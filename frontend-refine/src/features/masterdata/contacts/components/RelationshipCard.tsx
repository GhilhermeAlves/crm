"use client";

import { useState } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  useInboxAgents,
  useOmnichannelPermissions,
  useQueues,
} from "@/features/communication/omnichannel/hooks/useOmnichannel";
import { formatEventDate } from "@/features/communication/omnichannel/utils/messageDates";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useContactProfile, useUpdateContactProfile } from "../hooks/useContacts";
import type {
  ContactProfile,
  ContactProfileRequest,
  MessagingConsent,
} from "../types/contact.types";
import { ContactTags } from "./ContactTags";

export const CONSENT_LABELS: Record<MessagingConsent, string> = {
  UNKNOWN: t("profile.consent.unknown"),
  GRANTED: t("profile.consent.granted"),
  DENIED: t("profile.consent.denied"),
};

type Option = { id: string; name: string };
type Props = { companyId: string; contactId: string };

function Choice({
  id,
  label,
  empty,
  value,
  options,
  disabled,
  onChange,
}: {
  id: string;
  label: string;
  empty: string;
  value: string | null;
  options: Option[];
  disabled: boolean;
  onChange: (value: string | null) => void;
}) {
  return (
    <div className="space-y-1">
      <Label htmlFor={id}>{label}</Label>
      <select
        id={id}
        className="h-9 w-full rounded-md border border-input bg-background px-2 text-sm disabled:opacity-70"
        value={value ?? ""}
        disabled={disabled}
        onChange={(e) => onChange(e.target.value || null)}
      >
        <option value="">{empty}</option>
        {options.map((option) => (
          <option key={option.id} value={option.id}>
            {option.name}
          </option>
        ))}
      </select>
    </div>
  );
}

/** O valor atual sempre aparece, mesmo fora da lista (pessoa que saiu ou lista sem permissão). */
function withCurrent(options: Option[], id: string | null, name: string | null): Option[] {
  return !id || options.some((o) => o.id === id) ? options : [{ id, name: name ?? id }, ...options];
}

function ProfileForm({ companyId, contactId, profile }: Props & { profile: ContactProfile }) {
  const { can } = useAuthorization();
  const readOnly = !can("contact:update");
  const { canTakeover, canUpdate } = useOmnichannelPermissions();
  const { data: agents = [] } = useInboxAgents(!readOnly && (canTakeover || canUpdate));
  const { data: queues = [] } = useQueues();
  const save = useUpdateContactProfile(companyId, contactId);
  const [form, setForm] = useState<ContactProfileRequest>({
    consent: profile.consent,
    defaultQueueId: profile.defaultQueueId,
    defaultAssigneeId: profile.defaultAssigneeId,
    preferredPhone: profile.preferredPhone,
    companyName: profile.companyName,
    jobTitle: profile.jobTitle,
  });
  const set = (patch: Partial<ContactProfileRequest>) => setForm({ ...form, ...patch });
  const phones = profile.phones.map((phone) => ({ id: phone, name: phone }));

  return (
    <form
      className="space-y-4"
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate(form);
      }}
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <div className="space-y-1">
          <Label htmlFor="profile-company">{t("profile.company")}</Label>
          <Input
            id="profile-company"
            maxLength={150}
            value={form.companyName ?? ""}
            disabled={readOnly}
            onChange={(e) => set({ companyName: e.target.value || null })}
          />
        </div>
        <div className="space-y-1">
          <Label htmlFor="profile-job">{t("profile.jobTitle")}</Label>
          <Input
            id="profile-job"
            maxLength={100}
            value={form.jobTitle ?? ""}
            disabled={readOnly}
            onChange={(e) => set({ jobTitle: e.target.value || null })}
          />
        </div>
      </div>
      <div className="space-y-1">
        <Label htmlFor="profile-consent">{t("profile.consent")}</Label>
        <select
          id="profile-consent"
          className="h-9 w-full rounded-md border border-input bg-background px-2 text-sm disabled:opacity-70"
          value={form.consent}
          disabled={readOnly}
          onChange={(e) => set({ consent: e.target.value as MessagingConsent })}
        >
          {(Object.keys(CONSENT_LABELS) as MessagingConsent[]).map((consent) => (
            <option key={consent} value={consent}>
              {CONSENT_LABELS[consent]}
            </option>
          ))}
        </select>
        <p className="text-xs text-muted-foreground">{t("profile.consent.hint")}</p>
        {profile.consentHistory.length > 0 && (
          <details className="text-xs text-muted-foreground">
            <summary className="cursor-pointer">{t("profile.consent.history")}</summary>
            <ul className="mt-1 space-y-1">
              {profile.consentHistory.map((event) => (
                <li key={event.createdAt}>
                  {t("profile.consent.event", {
                    consent: CONSENT_LABELS[event.consent],
                    name: event.actorName ?? t("event.system"),
                    date: formatEventDate(event.createdAt),
                  })}
                </li>
              ))}
            </ul>
          </details>
        )}
      </div>
      <fieldset className="space-y-3">
        <legend className="text-sm font-semibold">{t("profile.portfolio")}</legend>
        <p className="text-xs text-muted-foreground">{t("profile.portfolio.hint")}</p>
        <Choice
          id="profile-queue"
          label={t("profile.portfolio.sector")}
          empty={t("profile.none")}
          value={form.defaultQueueId}
          options={withCurrent(queues, profile.defaultQueueId, profile.defaultQueueName)}
          disabled={readOnly}
          onChange={(defaultQueueId) => set({ defaultQueueId })}
        />
        <Choice
          id="profile-assignee"
          label={t("profile.portfolio.owner")}
          empty={t("profile.none")}
          value={form.defaultAssigneeId}
          options={withCurrent(agents, profile.defaultAssigneeId, profile.defaultAssigneeName)}
          disabled={readOnly}
          onChange={(defaultAssigneeId) => set({ defaultAssigneeId })}
        />
      </fieldset>
      <Choice
        id="profile-phone"
        label={t("profile.phone")}
        empty={t("profile.phone.auto")}
        value={form.preferredPhone}
        options={withCurrent(phones, profile.preferredPhone, profile.preferredPhone)}
        disabled={readOnly}
        onChange={(preferredPhone) => set({ preferredPhone })}
      />
      {!readOnly && (
        <Button type="submit" size="sm" disabled={save.isPending}>
          {t("common.save")}
        </Button>
      )}
    </form>
  );
}

/** Etiquetas, autorização de mensagens, carteira e número preferido do cliente. */
export function RelationshipCard({ companyId, contactId }: Props) {
  const profile = useContactProfile(companyId, contactId);
  return (
    <Card>
      <CardHeader className="pb-4">
        <CardTitle className="text-base font-semibold">{t("profile.title")}</CardTitle>
      </CardHeader>
      <CardContent className="space-y-6">
        {profile.isError && (
          <p role="alert" className="text-sm text-muted-foreground">
            {t("profile.error")}
          </p>
        )}
        <ContactTags companyId={companyId} contactId={contactId} />
        {profile.data && (
          <ProfileForm
            key={contactId}
            companyId={companyId}
            contactId={contactId}
            profile={profile.data}
          />
        )}
      </CardContent>
    </Card>
  );
}
