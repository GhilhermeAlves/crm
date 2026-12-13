"use client";

import { useEffect, useState } from "react";
import {
  AiAssistantWorkspace,
  resolveAssistantTab,
  type AssistantTab,
} from "@/features/automation/ai/components/AiAssistantWorkspace";

/** Léo: "/assistant?tab=conversa|hoje|crescer|relatorio". */
export default function AiAssistantPage() {
  const [tab, setTab] = useState<AssistantTab | null>(null);
  useEffect(() => {
    setTab(resolveAssistantTab(new URLSearchParams(window.location.search).get("tab")));
  }, []);
  if (!tab) return null;
  return <AiAssistantWorkspace initialTab={tab} />;
}
