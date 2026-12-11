import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { ConvertLeadDialog } from "@/features/sales/pipeline/components/ConvertLeadDialog";
import { EntryRuleForm } from "@/features/sales/pipeline/components/EntryRuleForm";
import { NewLeadsColumn } from "@/features/sales/pipeline/components/NewLeadsColumn";
import type { NewLead } from "@/features/sales/pipeline/types/pipeline.types";

const convert = vi.fn();
const save = vi.fn();
const rule = {
  enabled: false,
  target: "LEAD" as const,
  channelIds: [],
  onlyNew: true,
  repeatDays: 30,
  defaultValue: null,
  assignedTo: null,
};
vi.mock("@/features/sales/pipeline/hooks/useLeadEntry", () => ({
  useConvertLead: () => ({ mutate: convert, isPending: false }),
  useSaveEntryRule: () => ({ mutate: save, isPending: false }),
  useEntryRule: () => ({ data: { rule, channels: [{ id: "ch1", name: "Loja" }] } }),
}));
vi.mock("@/features/sales/pipeline/hooks/useBoard", () => ({
  useOpportunityAssignees: () => ({ data: [{ id: "u1", name: "Ana" }] }),
}));

const lead: NewLead = {
  id: "l1",
  contactId: "c1",
  contactName: "João",
  phone: "5511999998888",
  status: "NEW",
  source: "WHATSAPP",
  channelName: null,
  assigneeName: null,
  notes: "Primeira mensagem: oi",
  createdAt: "2026-12-10T10:00:00",
};

describe("Novos leads", () => {
  beforeEach(() => {
    convert.mockReset();
    save.mockReset();
  });

  it("mostra a fila e só oferece as ações permitidas", () => {
    const onConvert = vi.fn();
    render(<NewLeadsColumn data={{ total: 1, leads: [lead] }} onConvert={onConvert} />);
    expect(screen.getByText("João")).toBeTruthy();
    expect(screen.queryByText("Descartar")).toBeNull();
    fireEvent.click(screen.getByText("Virar oportunidade"));
    expect(onConvert).toHaveBeenCalledWith(lead);
  });

  it("converte com título e valor", () => {
    render(<ConvertLeadDialog companyId="c1" pipelineId="p1" lead={lead} onClose={vi.fn()} />);
    fireEvent.change(screen.getByLabelText("Valor (R$)"), { target: { value: "150.5" } });
    fireEvent.submit(screen.getByText("Salvar").closest("form")!);
    expect(convert.mock.calls[0][0]).toEqual({ leadId: "l1", title: "João", value: 150.5 });
  });

  it("configura a entrada direta com valor inicial e canal", () => {
    render(<EntryRuleForm companyId="c1" pipelineId="p1" />);
    expect(screen.queryByLabelText("Valor inicial (R$)")).toBeNull();
    fireEvent.click(screen.getByLabelText("Incluir no funil quem escrever para a empresa"));
    fireEvent.change(screen.getByLabelText("Colocar em"), { target: { value: "OPPORTUNITY" } });
    fireEvent.change(screen.getByLabelText("Valor inicial (R$)"), { target: { value: "100" } });
    fireEvent.click(screen.getByLabelText("Loja"));
    fireEvent.submit(screen.getByText("Salvar").closest("form")!);
    expect(save.mock.calls[0][0]).toEqual({
      ...rule,
      enabled: true,
      target: "OPPORTUNITY",
      defaultValue: 100,
      channelIds: ["ch1"],
    });
  });
});
