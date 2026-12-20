import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { useForm, type UseFormReturn } from "react-hook-form";
import { Form } from "@/components/ui/form";
import {
  workflowFormSchema,
  workflowFormToPayload,
  workflowToFormValues,
  type WorkflowFormValues,
} from "@/features/automation/workflows/schemas/workflow.schema";
import type { Workflow } from "@/features/automation/workflows/types/workflow.types";
import { AiEmailActionFields } from "@/features/automation/workflows/components/workflow-form/AiEmailActionFields";

const { previewMutate } = vi.hoisted(() => ({ previewMutate: vi.fn() }));

vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { companyId: "c1" } }),
}));
vi.mock("@/features/automation/agents/hooks/useAgents", () => ({
  useAgentsOverview: () => ({
    data: {
      agents: [
        { id: "a0", name: "Ana", category: "ATENDIMENTO", active: true },
        { id: "a1", name: "Redator", category: "EMAIL", active: true },
      ],
    },
  }),
}));
vi.mock("@/features/automation/workflows/hooks/useWorkflows", () => ({
  useWorkflowEmailPreview: () => ({ mutate: previewMutate, isPending: false }),
}));

const base = {
  name: "Follow-up",
  trigger: "OPPORTUNITY_STALLED" as const,
  stalledAfterHours: "72",
  conditions: [],
};

describe("ação SEND_AI_EMAIL: schema", () => {
  it("exige agente e objetivo", () => {
    const r = workflowFormSchema.safeParse({
      ...base,
      actions: [{ actionType: "SEND_AI_EMAIL", agentProfileId: "", objective: "" }],
    });
    expect(r.success).toBe(false);
  });

  it.each(["TASK_CREATED", "OPPORTUNITY_CREATED", "OPPORTUNITY_STAGE_CHANGED"] as const)(
    "recusa o gatilho %s (só negócio parado)",
    (trigger) => {
      const r = workflowFormSchema.safeParse({
        ...base,
        trigger,
        actions: [{ actionType: "SEND_AI_EMAIL", agentProfileId: "a1", objective: "Retomar" }],
      });
      expect(r.success).toBe(false);
      if (!r.success) {
        expect(r.error.issues.map((i) => i.message)).toContain(
          "E-mail da IA só funciona com o gatilho de negócio parado",
        );
      }
    },
  );

  it("aceita o gatilho de negócio parado", () => {
    const r = workflowFormSchema.safeParse({
      ...base,
      actions: [{ actionType: "SEND_AI_EMAIL", agentProfileId: "a1", objective: "Retomar" }],
    });
    expect(r.success).toBe(true);
  });

  it("monta a config com limites e a amostra", () => {
    const payload = workflowFormToPayload({
      ...base,
      actions: [
        {
          actionType: "SEND_AI_EMAIL",
          agentProfileId: "a1",
          objective: " Retomar ",
          maxSends: "2",
          everyHours: "72",
          previewedAt: "2026-12-20T10:00:00",
        },
      ],
    } as WorkflowFormValues);
    expect(payload.actions[0].config).toEqual({
      agentProfileId: "a1",
      objective: "Retomar",
      maxSends: 2,
      everyHours: 72,
      previewedAt: "2026-12-20T10:00:00",
    });
  });

  it("devolve o previewedAt ao editar (a edição recria as ações)", () => {
    const wf = {
      name: "W",
      description: null,
      trigger: "OPPORTUNITY_STALLED",
      conditions: [],
      actions: [
        {
          id: "x",
          actionType: "SEND_AI_EMAIL",
          sortOrder: 0,
          config: JSON.stringify({
            agentProfileId: "a1",
            objective: "Retomar",
            maxSends: 3,
            everyHours: 48,
            previewedAt: "2026-12-20T10:00:00",
          }),
        },
      ],
      stalledAfterHours: 72,
    } as unknown as Workflow;
    const payload = workflowFormToPayload(workflowToFormValues(wf));
    expect(payload.actions[0].config).toMatchObject({
      maxSends: 3,
      everyHours: 48,
      previewedAt: "2026-12-20T10:00:00",
    });
  });
});

let formRef: UseFormReturn<WorkflowFormValues>;
function Harness() {
  const form = useForm<WorkflowFormValues>({
    defaultValues: {
      ...base,
      actions: [
        {
          actionType: "SEND_AI_EMAIL",
          agentProfileId: "a1",
          objective: "Retomar o orçamento",
          maxSends: "2",
          everyHours: "72",
        },
      ],
    } as WorkflowFormValues,
  });
  formRef = form;
  return (
    <Form {...form}>
      <AiEmailActionFields
        index={0}
        control={form.control}
        setValue={form.setValue}
        stageName="Proposta"
      />
    </Form>
  );
}

const answerPreview = () =>
  previewMutate.mockImplementation((_req: unknown, opts: { onSuccess: (d: unknown) => void }) =>
    opts.onSuccess({ contactName: "Maria", subject: "Seu orçamento", body: "Olá Maria" }),
  );

describe("AiEmailActionFields", () => {
  beforeEach(() => {
    previewMutate.mockReset();
  });

  it("gera a amostra, mostra o assunto e grava previewedAt", async () => {
    answerPreview();
    render(<Harness />);
    fireEvent.click(screen.getByRole("button", { name: /Gerar amostra/ }));
    expect(previewMutate.mock.calls[0][0]).toEqual({
      agentProfileId: "a1",
      objective: "Retomar o orçamento",
      stageName: "Proposta",
    });
    expect(await screen.findByText("Seu orçamento")).toBeTruthy();
    await waitFor(() => expect(formRef.getValues("actions.0.previewedAt")).toBeTruthy());
  });

  it("apaga previewedAt ao mudar o objetivo", async () => {
    answerPreview();
    render(<Harness />);
    fireEvent.click(screen.getByRole("button", { name: /Gerar amostra/ }));
    await screen.findByText("Seu orçamento");
    fireEvent.change(screen.getByPlaceholderText(/retomar o orçamento/), {
      target: { value: "Outro objetivo" },
    });
    await waitFor(() => expect(formRef.getValues("actions.0.previewedAt")).toBeUndefined());
    expect(screen.queryByText("Seu orçamento")).toBeNull();
  });
});
