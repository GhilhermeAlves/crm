import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { SalesCenter } from "@/features/sales/playbook/components/SalesCenter";
import { PlaybookService } from "@/features/sales/playbook/services/playbook.service";

vi.mock("@/features/sales/playbook/services/playbook.service", () => ({
  PlaybookService: { save: vi.fn() },
}));

const stages = [
  { id: "s1", name: "Novo" },
  { id: "s2", name: "Proposta" },
];
const playbook = {
  version: 3,
  items: [
    {
      id: "q1",
      kind: "QUESTION" as const,
      stageId: "s1",
      title: null,
      body: "Como nos conheceu?",
      required: false,
      startsOn: null,
      endsOn: null,
    },
  ],
};

const show = (canEdit = true) =>
  render(
    <QueryClientProvider client={new QueryClient()}>
      <SalesCenter
        companyId="c1"
        pipelineId="p1"
        stages={stages}
        pipelineName="Vendas"
        playbook={playbook}
        canEdit={canEdit}
      />
    </QueryClientProvider>,
  );

describe("SalesCenter", () => {
  beforeEach(() => vi.mocked(PlaybookService.save).mockReset());

  it("mostra a etapa, o próximo passo e o que falta", () => {
    show();
    expect(screen.getByDisplayValue("Como nos conheceu?")).toBeTruthy();
    expect(screen.getByText("Antes de mover o negócio para Proposta, ele precisa:")).toBeTruthy();
    expect(screen.getAllByText("Nada escrito")).toHaveLength(4);
    fireEvent.click(screen.getAllByText("Proposta")[0]);
    expect(screen.getByText("Antes de ganhar o negócio, ele precisa:")).toBeTruthy();
  });

  it("grava a objeção nova e ignora campos vazios", async () => {
    vi.mocked(PlaybookService.save).mockResolvedValue({
      version: 4,
      items: [
        { ...playbook.items[0] },
        {
          id: "o1",
          kind: "OBJECTION",
          stageId: null,
          title: "está caro",
          body: "parcela em 10x",
          required: false,
          startsOn: null,
          endsOn: null,
        },
      ],
    });
    show();
    fireEvent.click(screen.getByText("outra pergunta"));
    fireEvent.click(screen.getAllByText("Objeções")[0]);
    fireEvent.click(screen.getByText("escreva a primeira objeção"));
    fireEvent.change(screen.getByLabelText("Ex.: está caro"), { target: { value: "está caro" } });
    fireEvent.change(screen.getByLabelText("Ex.: dá para parcelar em 10x sem juros"), {
      target: { value: "parcela em 10x" },
    });
    expect(screen.getByText("Alterações não salvas")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Salvar alterações" }));
    await waitFor(() => expect(PlaybookService.save).toHaveBeenCalled());
    const sent = vi.mocked(PlaybookService.save).mock.calls[0][2];
    expect(sent.version).toBe(3);
    expect(sent.items.map((i) => i.kind)).toEqual(["QUESTION", "OBJECTION"]);
    expect(sent.items[1]).toMatchObject({ title: "está caro", body: "parcela em 10x" });
    await waitFor(() => expect(screen.queryByText("Alterações não salvas")).toBeNull());
  });

  it("Cancelar volta ao que estava gravado", () => {
    show();
    fireEvent.change(screen.getByDisplayValue("Como nos conheceu?"), {
      target: { value: "outra" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Cancelar" }));
    expect(screen.getByDisplayValue("Como nos conheceu?")).toBeTruthy();
  });

  it("sem permissão não mostra os botões de editar", () => {
    show(false);
    expect(screen.queryByText("outra pergunta")).toBeNull();
    expect(screen.queryByLabelText("Apagar")).toBeNull();
  });
});
