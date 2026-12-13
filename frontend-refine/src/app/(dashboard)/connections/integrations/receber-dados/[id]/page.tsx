"use client";

import { useParams } from "next/navigation";
import { PageTitle } from "@/components/common/PageTitle";
import { InboundWebhookEditor } from "@/features/connections/components/integrations/InboundWebhookEditor";

export default function InboundWebhookPage() {
  const { id } = useParams<{ id: string }>();
  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <PageTitle>Receber dados</PageTitle>
      <InboundWebhookEditor id={id} />
    </div>
  );
}
