import { expect, test } from "@playwright/test";
import { login } from "./fixtures/auth";

/**
 * Assistente inicial da agenda. A empresa do seed começa sem agenda; numa nova
 * tentativa ela pode já estar pronta, e aí basta o calendário abrir direto.
 */
test("configura a agenda em três passos e abre o calendário", async ({ page }) => {
  test.setTimeout(120_000);
  await login(page);
  await page.goto("/agenda");

  const start = page.getByRole("button", { name: "Configurar agenda agora" });
  const today = page.getByRole("button", { name: "Hoje", exact: true });
  await expect(start.or(today)).toBeVisible({ timeout: 15_000 });
  // O calendário aparece enquanto a situação da agenda carrega.
  await page.waitForLoadState("networkidle");

  if (await start.isVisible()) {
    await start.click();
    const dialog = page.getByRole("dialog");
    await dialog.getByRole("checkbox").first().check();
    await dialog.getByRole("button", { name: "Continuar" }).click();
    await dialog.getByRole("button", { name: "Continuar" }).click();
    await dialog.getByRole("button", { name: "Concluir" }).click();
  }

  await expect(today).toBeVisible({ timeout: 15_000 });
  await page.reload();
  await expect(today).toBeVisible({ timeout: 15_000 });
  await expect(start).toBeHidden();
});
