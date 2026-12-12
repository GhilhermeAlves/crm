"use client";

import { useState, type FormEvent } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useContacts } from "@/features/masterdata/contacts/hooks/useContacts";
import { ContactCombobox } from "@/features/sales/scheduling/components/ContactCombobox";
import { useApprovedTemplates, useStartConversation } from "../../hooks/useTemplates";
import type { Channel, TemplateChoice } from "../../types/omnichannel.types";
import { isChoiceReady } from "../../utils/templates";
import { TemplatePicker } from "../TemplatePicker";

type Props = {
  channels: Channel[];
  onClose: () => void;
  onStarted: (conversationId: string) => void;
  /** Contato já escolhido (ex.: aberto de dentro do negócio). */
  initialContactId?: string;
};

const SELECT_CLASS = "h-10 w-full rounded-md border border-input bg-background px-3 text-sm";

/** A equipe escreve primeiro. Monte só quando for abrir: o formulário começa limpo. */
export function StartConversationDialog({ channels, onClose, onStarted, initialContactId }: Props) {
  const options = channels.filter((c) => c.type === "WHATSAPP" && c.status === "ACTIVE");
  const { can } = useAuthorization();
  const companyId = useAuth().user?.companyId ?? null;
  const askContact = can("contact:read");
  const { data: contacts = [] } = useContacts(askContact ? companyId : null);
  const [channelId, setChannelId] = useState(options.length === 1 ? options[0].id : "");
  const [contactId, setContactId] = useState<string | undefined>(initialContactId);
  const [phone, setPhone] = useState("");
  const [body, setBody] = useState("");
  const [choice, setChoice] = useState<TemplateChoice | null>(null);
  const [freeText, setFreeText] = useState(false);
  const start = useStartConversation();

  const channel = options.find((c) => c.id === channelId);
  const official = channel?.provider === "META_CLOUD";
  const useTemplate = official && !freeText;
  const { data: templates = [] } = useApprovedTemplates(useTemplate ? channelId : null);
  const contact = contacts.find((c) => c.id === contactId);
  const ready =
    !!channel &&
    (!!contactId || !!phone.trim()) &&
    (useTemplate ? isChoiceReady(templates, choice) : !!body.trim());

  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (!ready) return;
    start.mutate(
      {
        channelId,
        contactId,
        phone: phone.trim() || undefined,
        ...(useTemplate ? choice : { body: body.trim() }),
      },
      { onSuccess: ({ conversationId }) => onStarted(conversationId) },
    );
  };

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent aria-describedby={undefined}>
        <DialogHeader>
          <DialogTitle>{t("start.title")}</DialogTitle>
        </DialogHeader>
        {options.length === 0 ? (
          <p className="text-sm text-muted-foreground">{t("start.noChannel")}</p>
        ) : (
          <form onSubmit={submit} className="space-y-4">
            {options.length > 1 && (
              <div className="space-y-2">
                <Label htmlFor="start-channel">{t("start.channel")}</Label>
                <select
                  id="start-channel"
                  className={SELECT_CLASS}
                  value={channelId}
                  onChange={(e) => {
                    setChannelId(e.target.value);
                    setChoice(null);
                  }}
                >
                  <option value="">{t("start.chooseChannel")}</option>
                  {options.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>
            )}
            {askContact && (
              <div className="space-y-2">
                <Label>{t("start.contact")}</Label>
                <ContactCombobox
                  contacts={contacts}
                  value={contactId}
                  onChange={setContactId}
                  placeholder={t("start.chooseContact")}
                />
              </div>
            )}
            <div className="space-y-2">
              <Label htmlFor="start-phone">{t("start.phone")}</Label>
              <Input
                id="start-phone"
                type="tel"
                inputMode="tel"
                maxLength={30}
                placeholder="(11) 98888-7777"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
              />
              {contactId && <p className="text-xs text-muted-foreground">{t("start.phoneHint")}</p>}
            </div>
            {official && (
              <label className="flex items-start gap-2 text-sm">
                <input
                  type="checkbox"
                  className="mt-1"
                  checked={freeText}
                  onChange={(e) => setFreeText(e.target.checked)}
                />
                {t("start.freeText")}
              </label>
            )}
            {useTemplate ? (
              <TemplatePicker
                key={channelId}
                channelId={channelId}
                value={choice}
                onChange={setChoice}
                customerName={contact?.firstName ?? ""}
              />
            ) : (
              <div className="space-y-2">
                <Label htmlFor="start-body">{t("start.message")}</Label>
                <Textarea
                  id="start-body"
                  rows={3}
                  maxLength={4096}
                  value={body}
                  onChange={(e) => setBody(e.target.value)}
                />
              </div>
            )}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="outline" onClick={onClose}>
                {t("common.cancel")}
              </Button>
              <Button type="submit" disabled={!ready || start.isPending}>
                {t("start.submit")}
              </Button>
            </div>
          </form>
        )}
      </DialogContent>
    </Dialog>
  );
}
