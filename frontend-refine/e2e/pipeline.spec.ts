import { test, expect, type BrowserContext, type Page } from "@playwright/test";
import { login } from "./fixtures/auth";
import {
  cleanupBusiness,
  newRunId,
  purgeE2EPipelines,
  seedContacts,
  seedOpportunity,
  seedPipeline,
  type SeedContact,
  type SeedPipeline,
} from "./fixtures/seed";

/**
 * Task 4.3 — Pipeline / Negociações (seed E2E + fluxos pela UI).
 *
 * O kanban lista pipelines da empresa por created_at DESC, então o pipeline
 * criado pelo seed (mais recente) é sempre `activePipelines[0]` — e o board
 * mostra as 5 etapas padrão criadas junto (Novo → Fechamento).
 *
 * `purgeE2EPipelines` no beforeAll remove resíduos "E2E Pipeline" de runs
 * falhas, mantendo o board determinístico também em CI com retry.
 */
test.describe("Pipeline — seed E2E (Task 4.3)", () => {
  test.describe.configure({ timeout: 120_000 });

  let context: BrowserContext;
  let page: Page;
  let runId: string;
  let contact: SeedContact;
  let pipeline: SeedPipeline;
  let seedOppTitle: string;

  test.beforeAll(async ({ browser }) => {
    context = await browser.newContext({ baseURL: "http://localhost:3000" });
    page = await context.newPage();
    await login(page);
    runId = newRunId();

    await purgeE2EPipelines(page);
    pipeline = await seedPipeline(page, runId);
    contact = (await seedContacts(page, runId, 1))[0];
    seedOppTitle = `E2E Oportunidade ${runId}`;
    await seedOpportunity(page, pipeline, contact.id, seedOppTitle, 12_500);
  });

  test.afterAll(async () => {
    await cleanupBusiness(page, { contacts: [contact], pipeline });
    await context.close();
  });

  test("kanban renderiza as 5 etapas padrão e a oportunidade do seed", async () => {
    await page.goto("/pipeline");
    await expect(page.getByRole("heading", { name: pipeline.name })).toBeVisible();

    for (const stage of pipeline.stages) {
      await expect(page.getByText(stage.name, { exact: true }).first()).toBeVisible();
    }

    await expect(page.getByText(seedOppTitle)).toBeVisible();
  });

  test("cria uma oportunidade pelo modal (toast + card novo)", async () => {
    await page.goto("/pipeline");
    const newTitle = `E2E Nova ${runId}`;

    await page.getByRole("button", { name: "Novo negócio" }).first().click();
    await page.getByLabel("Título *").fill(newTitle);
    await page.getByLabel("Valor (R$)", { exact: true }).fill("1200");
    const dialog = page.getByRole("dialog");
    await dialog.getByRole("combobox").click();
    await page.getByPlaceholder("Buscar contato…").fill(contact.lastName);
    await page.getByRole("option", { name: new RegExp(contact.lastName) }).click();
    await page.getByRole("button", { name: "Criar Oportunidade" }).click();

    await expect(page.getByText("Oportunidade criada com sucesso")).toBeVisible();
    await expect(page.getByText(newTitle)).toBeVisible({ timeout: 15_000 });
  });

  test("move a oportunidade do seed para a etapa seguinte pelo menu Mover para", async () => {
    await page.goto("/pipeline");
    const title = page.getByRole("button", { name: seedOppTitle });
    await expect(title).toBeVisible();
    await title.hover();

    const card = title.locator("xpath=ancestor::div[.//button[@aria-label='Mover para']][1]");
    await card.getByRole("button", { name: "Mover para" }).click();
    await page
      .getByRole("menuitem", {
        name: [...pipeline.stages].sort((a, b) => a.order - b.order)[1].name,
      })
      .click();

    await expect(page.getByText("Oportunidade movida")).toBeVisible();
  });
});
