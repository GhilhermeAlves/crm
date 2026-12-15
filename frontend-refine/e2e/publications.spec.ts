import { test, expect } from "@playwright/test";
import { login } from "./fixtures/auth";

/** Publicações (V209) e métricas de campanhas contra o Postgres real: salvar, reabrir e listar. */
test.describe("Publicações", () => {
  test.describe.configure({ timeout: 120_000 });

  test("salva um rascunho com imagem e edita sem erro", async ({ page }) => {
    const title = `E2E Pub ${Date.now().toString(36)}`;
    await login(page);

    await page.goto("/publications/new");
    await page.getByLabel("Título interno").fill(title);
    await page.locator('input[type="file"]').setInputFiles({
      name: "e2e.png",
      mimeType: "image/png",
      buffer: Buffer.from(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==",
        "base64",
      ),
    });
    await expect(page.getByAltText("e2e.png")).toBeVisible({ timeout: 15_000 });

    const created = page.waitForResponse(
      (r) => r.request().method() === "POST" && r.url().endsWith("/publications"),
    );
    await page.getByRole("button", { name: "Salvar rascunho" }).click();
    const response = await created;
    expect(response.status()).toBe(201);
    const { id } = (await response.json()) as { id: string };

    // Regravar as mesmas mídias na mesma publicação já quebrou a persistência.
    await page.goto(`/publications/new?id=${id}`);
    await expect(page.getByLabel("Título interno")).toHaveValue(title, { timeout: 15_000 });
    await page.getByLabel("Legenda").fill("Legenda editada");
    const updated = page.waitForResponse(
      (r) => r.request().method() === "PUT" && r.url().endsWith(`/publications/${id}`),
    );
    await page.getByRole("button", { name: "Salvar rascunho" }).click();
    expect((await updated).status()).toBe(200);

    const listed = page.waitForResponse((r) => r.url().includes("/publications?"));
    await page.goto("/publications");
    const list = await listed;
    expect(list.status()).toBe(200);
    expect(await list.text()).toContain(title);
  });

  test("campanhas carregam com métricas e busca por nome", async ({ page }) => {
    await login(page);
    const metrics = page.waitForResponse((r) => r.url().endsWith("/campaigns/metrics"));
    await page.goto("/campaigns");
    expect((await metrics).status()).toBe(200);

    const search = page.waitForResponse((r) => r.url().includes("name=inexistente"));
    await page.getByLabel("Buscar campanha por nome").fill("inexistente");
    expect((await search).status()).toBe(200);
  });
});
