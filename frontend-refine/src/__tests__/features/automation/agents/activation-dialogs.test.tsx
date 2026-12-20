import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { ChannelLinkDialog } from "@/features/automation/agents/components/ChannelLinkDialog";
import { DeactivationDialog } from "@/features/automation/agents/components/DeactivationDialog";
import type { AgentChannel, AgentProfile } from "@/features/automation/agents/types/agents.types";

const linkMock = vi.fn();
const statusMock = vi.fn();

vi.mock("@/features/automation/agents/hooks/useAgents", () => ({
  useLinkChannel: () => ({ mutate: linkMock, isPending: false }),
  useSetAgentStatus: () => ({ mutate: statusMock, isPending: false }),
}));

const agent = (over: Partial<AgentProfile> = {}) =>
  ({ id: "a1", name: "Júlia · Agendamento", isDefault: false, ...over }) as AgentProfile;

const channel = (over: Partial<AgentChannel> = {}): AgentChannel => ({
  id: "c1",
  name: "WhatsApp",
  externalId: "crm-1dae4e0c-dbe9-4640-ae9c-b6e2f0607815",
  status: "ACTIVE",
  type: "WHATSAPP",
  agentProfileId: null,
  ...over,
});

beforeEach(() => {
  linkMock.mockReset();
  statusMock.mockReset();
});

describe("ChannelLinkDialog", () => {
  it("fecha sozinho depois de vincular", () => {
    linkMock.mockImplementation((_args, opts) => opts?.onSuccess?.());
    const onOpenChange = vi.fn();
    render(
      <ChannelLinkDialog
        open
        onOpenChange={onOpenChange}
        agent={agent()}
        agents={[agent()]}
        channels={[channel()]}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Vincular" }));

    expect(linkMock).toHaveBeenCalledWith(
      { channelId: "c1", agentProfileId: "a1" },
      expect.anything(),
    );
    expect(onOpenChange).toHaveBeenCalledWith(false);
  });
});

describe("DeactivationDialog", () => {
  it("mostra os números vinculados com Resolver e desliga", () => {
    const onUnlink = vi.fn();
    render(
      <DeactivationDialog
        agent={agent()}
        channels={[channel({ agentProfileId: "a1" })]}
        onOpenChange={vi.fn()}
        onUnlink={onUnlink}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Resolver" }));
    expect(onUnlink).toHaveBeenCalled();

    fireEvent.click(screen.getByRole("button", { name: "Desligar" }));
    expect(statusMock).toHaveBeenCalledWith({ id: "a1", status: "PAUSADO" }, expect.anything());
  });

  it("o agente padrão não pode ser desligado", () => {
    render(
      <DeactivationDialog
        agent={agent({ isDefault: true })}
        channels={[]}
        onOpenChange={vi.fn()}
      />,
    );

    expect(screen.getByText(/torne outro agente padrão/)).toBeTruthy();
    expect((screen.getByRole("button", { name: "Desligar" }) as HTMLButtonElement).disabled).toBe(
      true,
    );
  });
});
