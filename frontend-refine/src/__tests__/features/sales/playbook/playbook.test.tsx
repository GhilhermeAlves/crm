import { beforeEach, describe, expect, it, vi } from "vitest";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen } from "@testing-library/react";
import { PlaybookEditor } from "@/features/sales/playbook/components/PlaybookEditor";
import { SalesGuide } from "@/features/sales/playbook/components/SalesGuide";
import type { PlaybookItem } from "@/features/sales/playbook/types/playbook.types";
import { isExpired } from "@/features/sales/playbook/utils/playbook";

const save = vi.fn();
const check = vi.fn();
let allowed: string[] = [];
let open = true;

const item = (over: Partial<PlaybookItem>): PlaybookItem => ({
  id: "i1",
  kind: "OBJECTION",
  stageId: null,
  title: "Está caro",
  body: "Podemos parcelar",
  required: false,
  startsOn: null,
  endsOn: null,
  ...over,
});

vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can: (permission: string) => allowed.includes(permission) }),
}));
vi.mock("@/features/automation/ai/components/AiPipelineLimitNotice", () => ({
  AiPipelineLimitNotice: () => null,
  usePipelineAiBlocked: () => false,
}));
vi.mock("@/features/sales/playbook/hooks/usePlaybook", () => ({
  useSavePlaybook: () => ({ mutate: save, isPending: false }),
  useCheckStep: () => ({ mutate: check, isPending: false }),
  useSalesGuide: () => ({
    data: {
      stageName: "Novo",
      open,
      steps: [
        { id: "s1", text: "Confirmar orçamento", required: true, done: false },
        { id: "s2", text: "Enviar fotos", required: false, done: true, doneBy: "Ana" },
      ],
      items: [item({})],
    },
  }),
}));

describe("Manual de vendas", () => {
  beforeEach(() => {
    save.mockReset();
    check.mockReset();
    allowed = ["opportunity:update"];
    open = true;
  });

  it("marca o passo e mostra o que falta", () => {
    render(<SalesGuide companyId="c1" opportunityId="o1" />);
    expect(screen.getByText("Novo: 1 de 2 passos")).toBeTruthy();
    expect(screen.getByText("Podemos parcelar")).toBeTruthy();
    fireEvent.click(screen.getByLabelText("Confirmar orçamento"));
    expect(check.mock.calls[0][0]).toEqual({ itemId: "s1", done: true });
  });

  it("oportunidade concluída não deixa marcar", () => {
    open = false;
    render(<SalesGuide companyId="c1" opportunityId="o1" />);
    fireEvent.click(screen.getByLabelText("Confirmar orçamento"));
    expect(check).not.toHaveBeenCalled();
  });

  it("grava o manual inteiro, com a versão aberta e os itens novos", () => {
    render(
      <PlaybookEditor
        companyId="c1"
        pipelineId="p1"
        stages={[{ id: "st1", name: "Novo" }]}
        playbook={{ version: 3, items: [item({})] }}
        canEdit
      />,
      {
        wrapper: ({ children }) => (
          <QueryClientProvider client={new QueryClient()}>{children}</QueryClientProvider>
        ),
      },
    );
    expect(screen.getByText("Nada escrito")).toBeTruthy();
    fireEvent.click(screen.getByText("Adicionar passo"));
    fireEvent.change(screen.getByLabelText("Passo"), { target: { value: "Marcar visita" } });
    fireEvent.submit(screen.getByText("Salvar").closest("form")!);
    expect(save.mock.calls[0][0]).toEqual({
      version: 3,
      items: [
        item({}),
        item({
          id: null,
          kind: "STEP",
          stageId: "st1",
          title: null,
          body: "Marcar visita",
          required: true,
        }),
      ],
    });
  });

  it("oferta vence só depois do último dia", () => {
    const offer = item({ kind: "OFFER", endsOn: "2026-12-10" });
    expect(isExpired(offer, "2026-12-10")).toBe(false);
    expect(isExpired(offer, "2026-12-11")).toBe(true);
  });
});
