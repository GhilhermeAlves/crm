import { AssistantConversation } from "@/features/automation/assistant/components/AssistantConversation";

export default function AssistantConversationPage({
  params,
}: {
  params: { conversationId: string };
}) {
  return <AssistantConversation conversationId={params.conversationId} />;
}
