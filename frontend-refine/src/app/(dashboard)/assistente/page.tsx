import { AssistantConversation } from "@/features/automation/assistant/components/AssistantConversation";

type Props = { searchParams: { pergunta?: string | string[] } };

/** Conversa nova; "?pergunta=" já vem escrita no campo, sem enviar. */
export default function AssistantPage({ searchParams }: Props) {
  const { pergunta } = searchParams;
  return <AssistantConversation question={typeof pergunta === "string" ? pergunta : ""} />;
}
