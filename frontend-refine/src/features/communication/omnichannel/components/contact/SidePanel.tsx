"use client";

import Link from "next/link";
import {
  BriefcaseBusiness,
  ClipboardList,
  ExternalLink,
  History,
  ListTodo,
  Paperclip,
  User,
  Users,
  X,
  type LucideIcon,
} from "lucide-react";
import { LionIcon } from "@/components/brand/LionIcon";
import { t } from "@/i18n";
import { Avatar, AvatarFallback, AvatarImage } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { useAiPermissions } from "@/features/automation/ai/hooks/useAi";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useCompanyId } from "@/features/identity/auth/hooks/useCompanyId";
import { useLocalStorage } from "@/hooks/useLocalStorage";
import { cn } from "@/lib/utils";
import type { ConversationDetail } from "../../types/omnichannel.types";
import { conversationTitle, initials } from "../../utils/inbox";
import { AiTab } from "./AiTab";
import { CustomerTab } from "./CustomerTab";
import { DealTab } from "./DealTab";
import { FilesTab } from "./FilesTab";
import { LogTab } from "./LogTab";
import { PendingTab } from "./PendingTab";
import { ProtocolTab } from "./ProtocolTab";

type Tab = "deal" | "customer" | "protocol" | "pending" | "files" | "ai" | "log";
type TabInfo = { id: Tab; label: string; icon: LucideIcon };

const CUSTOMER_TAB: TabInfo = { id: "customer", label: t("panel.tab.customer"), icon: User };

const TABS: TabInfo[] = [
  { id: "deal", label: t("panel.tab.deal"), icon: BriefcaseBusiness },
  CUSTOMER_TAB,
  { id: "protocol", label: t("panel.tab.protocol"), icon: ClipboardList },
  { id: "pending", label: t("panel.tab.pending"), icon: ListTodo },
  { id: "files", label: t("panel.tab.files"), icon: Paperclip },
  { id: "ai", label: t("panel.tab.ai"), icon: LionIcon },
  { id: "log", label: t("panel.tab.log"), icon: History },
];

type Props = {
  conversation: ConversationDetail;
  /** Sem ele, o botão de recolher não aparece (painel dentro de um Sheet). */
  onClose?: () => void;
};

/** Painel à direita da conversa. Só a aba aberta busca os próprios dados. */
export function SidePanel({ conversation, onClose }: Props) {
  const { can } = useAuthorization();
  const { canSuggest } = useAiPermissions();
  const companyId = useCompanyId();
  const contactId = can("contact:read") && !conversation.isGroup ? conversation.contactId : null;
  const customer = companyId && contactId ? { companyId, contactId } : null;
  const title = conversationTitle(conversation);
  const [saved, setSaved] = useLocalStorage<Tab>("inbox:side-panel-tab", "customer");

  // Negócio, Pendências e Arquivos são do cliente: sem ele, não há o que mostrar.
  const allowed: Record<Tab, boolean> = {
    deal: !!customer && can("opportunity:read"),
    customer: true,
    protocol: true,
    pending: !!customer && can("task:read"),
    files: !!customer,
    ai: canSuggest,
    log: true,
  };
  const tabs = TABS.filter((tab) => allowed[tab.id]);
  const active = tabs.find((tab) => tab.id === saved) ?? CUSTOMER_TAB;

  const noContact = conversation.contactId ? t("panel.forbidden") : t("panel.none");

  return (
    <aside aria-label={t("panel.contactData")} className="flex h-full min-h-0 flex-col">
      {/* No Sheet, o botão de fechar dele fica no canto direito. */}
      <div className={cn("flex items-center gap-3 border-b px-4 py-2.5", !onClose && "pr-12")}>
        <Avatar className="h-10 w-10">
          {conversation.contactAvatarUrl && (
            <AvatarImage src={conversation.contactAvatarUrl} alt="" />
          )}
          <AvatarFallback className="bg-primary/10 font-semibold text-primary">
            {conversation.isGroup ? <Users className="h-5 w-5" /> : initials(title)}
          </AvatarFallback>
        </Avatar>
        <div className="min-w-0 flex-1">
          <p className="truncate text-sm font-semibold" title={title}>
            {title}
          </p>
          {!conversation.isGroup && title !== conversation.externalPhone && (
            <p className="truncate text-xs text-muted-foreground">{conversation.externalPhone}</p>
          )}
        </div>
        {contactId && (
          <Button asChild variant="ghost" size="icon" className="h-8 w-8 shrink-0">
            <Link
              href={`/contacts/${contactId}`}
              aria-label={t("panel.open")}
              title={t("panel.open")}
            >
              <ExternalLink className="h-4 w-4" />
            </Link>
          </Button>
        )}
        {onClose && (
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="h-8 w-8 shrink-0"
            aria-label={t("panel.close")}
            onClick={onClose}
          >
            <X className="h-4 w-4" />
          </Button>
        )}
      </div>
      <Tabs
        value={active.id}
        onValueChange={(value) => setSaved(value as Tab)}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList className="mx-4 mt-3 flex">
          {tabs.map(({ id, label, icon: Icon }) => (
            <TabsTrigger
              key={id}
              value={id}
              aria-label={label}
              title={label}
              className="flex-1 px-1"
            >
              <Icon className="h-4 w-4" aria-hidden />
            </TabsTrigger>
          ))}
        </TabsList>
        {/* A chave recomeça a aba ao trocar de conversa: nada digitado passa para outro cliente. */}
        <TabsContent
          key={conversation.id}
          value={active.id}
          className="mt-0 min-h-0 flex-1 space-y-4 overflow-y-auto p-4"
        >
          <h2 className="text-sm font-semibold">{active.label}</h2>
          {active.id === "customer" &&
            (customer ? (
              <CustomerTab {...customer} />
            ) : (
              <p className="text-center text-sm text-muted-foreground">
                {conversation.isGroup ? t("panel.group") : noContact}
              </p>
            ))}
          {active.id === "deal" && customer && <DealTab {...customer} />}
          {active.id === "pending" && customer && (
            <PendingTab {...customer} conversationId={conversation.id} />
          )}
          {active.id === "files" && customer && <FilesTab {...customer} />}
          {active.id === "protocol" && <ProtocolTab conversation={conversation} />}
          {active.id === "ai" && <AiTab conversationId={conversation.id} />}
          {active.id === "log" && <LogTab conversationId={conversation.id} />}
        </TabsContent>
      </Tabs>
    </aside>
  );
}
