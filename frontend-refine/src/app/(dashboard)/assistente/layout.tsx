import type { ReactNode } from "react";
import { AssistantShell } from "@/features/automation/assistant/components/AssistantShell";

export default function AssistantLayout({ children }: { children: ReactNode }) {
  return <AssistantShell>{children}</AssistantShell>;
}
