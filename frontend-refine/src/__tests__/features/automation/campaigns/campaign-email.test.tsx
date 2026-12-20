import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { EmailSamples } from "@/features/automation/campaigns/components/EmailSamples";
import { CampaignWizard } from "@/features/automation/campaigns/components/CampaignWizard";
import type { Campaign } from "@/features/automation/campaigns/types/campaign.types";

const previewMutateAsync = vi.fn();
const attachMutateAsync = vi.fn();

vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { companyId: "co1" } }),
}));
vi.mock("@/features/automation/campaigns/hooks/useCampaigns", () => ({
  useCreateCampaign: () => ({ mutateAsync: vi.fn(), isPending: false }),
  useUpdateCampaign: () => ({ mutateAsync: vi.fn().mockResolvedValue({}), isPending: false }),
  useAttachChannel: () => ({ mutateAsync: attachMutateAsync, isPending: false }),
  useTemplates: () => ({ data: { content: [] } }),
  useCampaignEmailPreview: () => ({ mutateAsync: previewMutateAsync, isPending: false }),
}));
vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useChannels: () => ({ data: [] }),
}));
vi.mock("@/features/automation/agents/hooks/useAgents", () => ({
  useAgentsOverview: () => ({
    data: {
      agents: [
        { id: "a1", name: "Eva", category: "EMAIL", active: true },
        { id: "a2", name: "Ana", category: "VENDAS", active: true },
      ],
    },
  }),
}));
vi.mock("@/features/masterdata/company/mail/useCompanyMailStatus", () => ({
  useCompanyMailStatus: () => ({ data: true }),
}));

const emailCampaign = {
  id: "camp1",
  companyId: "co1",
  name: "Fim de ano",
  description: null,
  status: "DRAFT",
  audienceType: "CONTACTS",
  audienceCriteria: null,
  channelType: "EMAIL",
  agentProfileId: "a1",
  objective: "Convidar para o kit",
  previewedAt: null,
  providerChannelId: null,
  templateId: null,
  scheduledAt: null,
} as unknown as Campaign;

describe("EmailSamples", () => {
  it("mostra assunto, pessoa e corpo de cada amostra", () => {
    render(
      <EmailSamples
        samples={[
          {
            contactName: "Raquel Alves",
            subject: "Seu kit de fim de ano",
            body: "Oi Raquel,\n\nTudo bem?",
          },
          { contactName: "Heliton", subject: "Lembrancinhas", body: "Oi Heliton" },
        ]}
      />,
    );
    expect(screen.getByText("Seu kit de fim de ano")).toBeTruthy();
    expect(screen.getByText(/Raquel Alves/)).toBeTruthy();
    expect(screen.getByText(/Tudo bem\?/)).toBeTruthy();
    expect(screen.getByText("Lembrancinhas")).toBeTruthy();
  });
});

describe("CampaignWizard com e-mail", () => {
  beforeEach(() => {
    previewMutateAsync.mockReset();
    attachMutateAsync.mockReset().mockResolvedValue({});
  });

  const goToMessageStep = () => {
    for (let i = 0; i < 3; i++) fireEvent.click(screen.getByRole("button", { name: /Próximo/ }));
  };

  it("exige ver as amostras antes de avançar para o agendamento", async () => {
    previewMutateAsync.mockResolvedValue([
      { contactName: "Raquel", subject: "Assunto da Eva", body: "Oi Raquel" },
    ]);
    render(<CampaignWizard campaign={emailCampaign} />);
    goToMessageStep();

    expect(screen.getByText("Agente que escreve")).toBeTruthy();
    expect(screen.getByText("Objetivo")).toBeTruthy();
    const nextBtn = screen.getByRole("button", { name: /Próximo/ }) as HTMLButtonElement;
    expect(nextBtn.disabled).toBe(true);

    fireEvent.click(screen.getByRole("button", { name: /Ver 3 amostras/ }));
    await waitFor(() => expect(screen.getByText("Assunto da Eva")).toBeTruthy());
    expect(attachMutateAsync).toHaveBeenCalledWith({
      id: "camp1",
      data: { channelType: "EMAIL", agentProfileId: "a1", objective: "Convidar para o kit" },
    });
    expect((screen.getByRole("button", { name: /Próximo/ }) as HTMLButtonElement).disabled).toBe(
      false,
    );
  });

  it("pede novas amostras depois de editar o objetivo", async () => {
    previewMutateAsync.mockResolvedValue([{ contactName: "R", subject: "S1", body: "b" }]);
    render(<CampaignWizard campaign={emailCampaign} />);
    goToMessageStep();
    fireEvent.click(screen.getByRole("button", { name: /Ver 3 amostras/ }));
    await waitFor(() => expect(screen.getByText("S1")).toBeTruthy());

    fireEvent.change(screen.getByLabelText("Objetivo"), { target: { value: "Outro objetivo" } });
    expect(screen.queryByText("S1")).toBeNull();
    expect((screen.getByRole("button", { name: /Próximo/ }) as HTMLButtonElement).disabled).toBe(
      true,
    );
  });
});
