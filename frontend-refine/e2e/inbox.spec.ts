import { test, expect, type BrowserContext, type Page } from "@playwright/test";
import { login } from "./fixtures/auth";

/**
 * Task 4.3 — Inbox (conversas do seed e2e/seed/inbox.sql).
 *
 * O seed SQL é aplicado pelo job `e2e` (após o healthcheck do backend) e cria
 * 2 conversas do provedor FAKE na empresa default:
 *   - 5511999990001: 2 mensagens INBOUND, unread_count = 2;
 *   - 5511999990002: 1 mensagem INBOUND, unread_count = 0.
 *
 * No layout ClickMassa a tela abre em "Minhas"; as conversas do seed estão com a
 * IA, então a spec usa a aba "Todas" (não depende de quem já foi aceita numa
 * tentativa anterior). Para responder é preciso aceitar a conversa.
 *
 * O envio sai pela fila e usa o FakeProvider, que confirma com SENT, então a spec valida que a mensagem aparece no thread e o badge
 * de não-lidas zera ("Em dia") ao abrir a conversa.
 */
test.describe("Inbox — conversas do seed (Task 4.3)", () => {
  test.describe.configure({ timeout: 120_000 });

  const CONV1_PHONE = "5511999990001";
  const CONV2_PHONE = "5511999990002";

  let context: BrowserContext;
  let page: Page;

  test.beforeAll(async ({ browser }) => {
    context = await browser.newContext({ baseURL: "http://localhost:3000" });
    page = await context.newPage();
    await login(page);
  });

  test.afterAll(async () => {
    await context.close();
  });

  // Botão da conversa no ConversationList (Button com externalPhone).
  function conversation(phone: string) {
    return page.getByRole("button").filter({ hasText: phone });
  }

  async function openInbox(tab: RegExp = /^Todas/) {
    await page.goto("/inbox");
    await page.getByRole("tab", { name: tab }).click();
  }

  test("lista as conversas do seed (telefone + contador de não-lidas)", async () => {
    await openInbox();
    await expect(page.getByRole("heading", { name: "Conversas", exact: true })).toBeVisible();

    const conv1 = conversation(CONV1_PHONE);
    await expect(conv1).toBeVisible();
    await expect(conv1.getByText("2", { exact: true })).toBeVisible();

    await expect(conversation(CONV2_PHONE)).toBeVisible();
  });

  test("abre a conversa e carrega o thread (mensagens do seed)", async () => {
    await openInbox();
    await conversation(CONV1_PHONE).click();

    // Mensagem mais antiga só existe no thread (a lista mostra a última como preview).
    await expect(page.getByText("Olá! Quero saber mais sobre o plano.")).toBeVisible({
      timeout: 15_000,
    });

    // Ao abrir, unread_count zera => thread exibe "Em dia".
    await expect(page.getByText("Em dia")).toBeVisible({ timeout: 15_000 });
  });

  test("pesquisa dentro das mensagens da conversa", async () => {
    await openInbox();
    await conversation(CONV1_PHONE).click();
    await page.getByRole("button", { name: "Buscar nesta conversa" }).click();
    await page.getByLabel("Texto a buscar").fill("saber mais sobre o plano");

    await expect(page.getByText("1 de 1")).toBeVisible({ timeout: 15_000 });
    await expect(page.locator("mark")).toBeVisible();
  });

  test("aceita a conversa, envia mensagem e replica no thread (FakeProvider)", async () => {
    await openInbox();
    await conversation(CONV1_PHONE).click();

    const body = `E2E mensagem ${Date.now()}`;
    const input = page.getByPlaceholder(/Escreva sua mensagem/);
    const accept = page.getByRole("button", { name: "Aceitar", exact: true });
    await expect(input.or(accept)).toBeVisible({ timeout: 15_000 });
    if (await accept.isVisible()) await accept.click();
    await expect(input).toBeVisible({ timeout: 15_000 });
    await input.fill(body);
    await input.press("Enter");

    // O texto aparece no thread e na prévia da conversa na lista: basta um visível.
    await expect(page.getByText(body).first()).toBeVisible({ timeout: 15_000 });

    // O envio sai pela fila: o consumidor confirma e a bolha passa de "Enviando…" para "Enviada".
    const bubble = page.locator('[id^="message-"]').filter({ hasText: body });
    await expect(bubble.getByText(/Enviada/)).toBeVisible({ timeout: 30_000 });
  });

  test("coloca a conversa em espera e ela vai para Em espera", async () => {
    await openInbox();
    await conversation(CONV2_PHONE).click();
    await page.getByRole("button", { name: "Colocar em espera", exact: true }).click();
    await page.getByRole("button", { name: "Em 1 hora" }).click();
    await expect(page.getByText(/Em espera até/)).toBeVisible({ timeout: 15_000 });

    await page.getByRole("tab", { name: /^Em espera/ }).click();
    await expect(conversation(CONV2_PHONE)).toBeVisible({ timeout: 15_000 });
  });
});
