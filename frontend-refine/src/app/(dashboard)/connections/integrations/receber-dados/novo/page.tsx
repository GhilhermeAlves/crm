"use client";

import { PageTitle } from "@/components/common/PageTitle";
import { NewInboundWebhook } from "@/features/connections/components/integrations/InboundWebhookEditor";

export default function NewInboundWebhookPage() {
  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <PageTitle>Receber dados</PageTitle>
      <NewInboundWebhook />
    </div>
  );
}
