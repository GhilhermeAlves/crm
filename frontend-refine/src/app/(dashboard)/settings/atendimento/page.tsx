"use client";

import { PageTitle } from "@/components/common/PageTitle";
import { CloseReasonsCard } from "@/features/communication/omnichannel/components/CloseReasonsCard";
import { FlowsCard } from "@/features/communication/omnichannel/components/FlowsCard";
import { IgnoredContactsCard } from "@/features/communication/omnichannel/components/IgnoredContactsCard";
import { QueuesCard } from "@/features/communication/omnichannel/components/QueuesCard";
import { QuickRepliesCard } from "@/features/communication/omnichannel/components/QuickRepliesCard";
import { SlaCard } from "@/features/communication/omnichannel/components/SlaCard";
import { TemplatesCard } from "@/features/communication/omnichannel/components/TemplatesCard";
import {
  useChannels,
  useOmnichannelPermissions,
} from "@/features/communication/omnichannel/hooks/useOmnichannel";

/** Configurações › Atendimento: filas, modelos, SLA, respostas rápidas, fluxos e motivos. */
export default function AttendanceSettingsPage() {
  const { data: channels } = useChannels();
  const { canUpdate } = useOmnichannelPermissions();

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="space-y-1">
        <PageTitle>Atendimento</PageTitle>
        <p className="text-sm text-muted-foreground">
          Como a equipe atende nas Conversas: filas, modelos, prazos, respostas e fluxos.
        </p>
      </div>
      <QueuesCard canEdit={canUpdate} />
      <TemplatesCard channels={channels ?? []} canEdit={canUpdate} />
      <SlaCard canEdit={canUpdate} />
      <CloseReasonsCard canEdit={canUpdate} />
      <QuickRepliesCard canEdit={canUpdate} />
      <FlowsCard canEdit={canUpdate} />
      <IgnoredContactsCard canEdit={canUpdate} />
    </div>
  );
}
