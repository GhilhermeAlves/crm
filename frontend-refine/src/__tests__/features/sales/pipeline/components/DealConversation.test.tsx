import { describe, expect, it, vi } from "vitest";
import { render, screen } from "@testing-library/react";

const thread = vi.fn();
vi.mock("@/features/communication/omnichannel/components/ChatThread", () => ({
  ChatThread: (props: { canSend: boolean; channelProblem: string | null }) => {
    thread(props);
    return <div>conversa</div>;
  },
}));
const channelStatus = { value: "ACTIVE" };
vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useConversation: (id: string | null) => ({
    data: id ? { id, channelId: "ch1" } : undefined,
    isLoading: false,
    isError: false,
  }),
  useChannels: () => ({
    isSuccess: true,
    data: [{ id: "ch1", name: "WhatsApp", status: channelStatus.value }],
  }),
  useSendMessage: () => ({ isPending: false, mutate: vi.fn() }),
  useOmnichannelPermissions: () => ({ canSend: true }),
}));

vi.mock("@tanstack/react-query", () => ({
  useQueryClient: () => ({ invalidateQueries: vi.fn() }),
}));
vi.mock("@/features/communication/omnichannel/components/inbox/StartConversationDialog", () => ({
  StartConversationDialog: () => null,
}));

import { DealConversation } from "@/features/sales/pipeline/components/detail/DealConversation";

describe("DealConversation", () => {
  it("sem conversa avisa", () => {
    render(<DealConversation conversationId={null} contactId="c1" />);
    expect(screen.getByRole("button", { name: "Iniciar conversa" })).toBeTruthy();
    expect(screen.queryByText("conversa")).toBeNull();
  });

  it("abre a conversa e responde pelo canal ativo", () => {
    render(<DealConversation conversationId="c1" contactId="c1" />);
    expect(screen.getByText("conversa")).toBeTruthy();
    expect(thread).toHaveBeenLastCalledWith(
      expect.objectContaining({ canSend: true, channelProblem: null }),
    );
  });

  it("canal desligado não deixa responder", () => {
    channelStatus.value = "INACTIVE";
    render(<DealConversation conversationId="c1" contactId="c1" />);
    expect(thread).toHaveBeenLastCalledWith(
      expect.objectContaining({ canSend: false, channelProblem: "inactive" }),
    );
  });
});
