"use client";

import { PageTitle } from "@/components/common/PageTitle";
import { NewInboundWebhook } from "@/features/connections/components/integrations/InboundWebhookEditor";

export default function NewInboundWebhookPage() {
  return (
    <div className="w-full space-y-6">
      <PageTitle>Receber dados</PageTitle>
      <NewInboundWebhook />
    </div>
  );
}
