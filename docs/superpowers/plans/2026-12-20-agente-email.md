# Agente de e-mail Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Eva (agente de IA de categoria `EMAIL`) escreve um e-mail por pessoa e envia pela conta SMTP da empresa em Campanhas (canal E-mail) e em follow-up de Workflows (ação `SEND_AI_EMAIL` com o gatilho "negócio parado").

**Architecture:** Um serviço central `AiEmailService` (escrever com a IA + montar HTML com rodapé de descadastro + conferir descadastro/consentimento + enviar pelo SMTP da empresa) é usado pelo disparador de campanha `EmailCampaignDispatcher` e pela ação/scanner de follow-up. Campanhas e Workflows existentes ganham só o caminho do e-mail; público, métricas, condições e histórico são reaproveitados.

**Tech Stack:** Spring Boot 3.5 (Java 25), NamedParameterJdbcTemplate, Flyway (Postgres com RLS), JUnit 5 + Mockito + AssertJ; Next.js + React Query + vitest (frontend-refine).

**Spec:** `docs/superpowers/specs/2026-12-20-agente-email-design.md`

## Global Constraints

- Migration nova: `V221__ai_email_agent.sql` (última existente: V220). Não há banco local: conferir nomes contra colisão, RLS `tenant_isolation_policy` (padrão de `V216__ai_knowledge_chunks.sql`) e `GRANT SELECT, INSERT, UPDATE, DELETE ... TO crm_app`.
- Agente de e-mail = `category = 'EMAIL'` (sem coluna nova).
- Toda regra/guarda nova deixa o `CRM_ADMIN` passar (não há guarda de papel nova neste plano).
- Corpo da IA é texto: sempre escapado antes de virar HTML.
- Descadastro bloqueia só e-mail; token HMAC-SHA256 com `app.security.secret-key` (`TENANT_SECRET_KEY`).
- Links públicos usam `app.mail.frontend-base-url`.
- Rotas públicas novas começam com `/api/v1/public/email/` (permitAll + bloco nginx).
- Limites: assunto ≤ 120 caracteres (coluna 200), corpo ≤ 4000; `maxSends` 1–5 (padrão 2); `everyHours` 24–336 (padrão 72); scanner ≤ 50 envios por empresa por rodada.
- Testes do backend: o usuário roda `mvn test` (não rodar a suíte inteira; compilar com `mvn -q -o test-compile` e rodar só a classe nova quando o passo pedir).
- Front: `npx prettier --check --end-of-line auto` em todo arquivo alterado; vitest só dos arquivos tocados, e a suíte do módulo antes do commit final.
- Textos de tela em pt-BR, frases curtas.

---

## File Structure

Backend (`backend/src/main/java/com/becommerce/crm/...`):

| Arquivo | Responsabilidade |
|---|---|
| `resources/db/migration/V221__ai_email_agent.sql` | colunas de campanha, `email_subject`, `contacts.email_opt_out_at`, tabela `ai_email_followups` |
| `automation/ai/domain/AgentProfile.java` | `CATEGORIES` + `EMAIL`; `isEmailAgent()` |
| `automation/ai/application/template/AgentTemplateCatalog.java` | template `email_campanhas` (Eva) |
| `automation/ai/application/template/AgentTemplateIntents.java` | intenções da Eva |
| `automation/ai/application/service/AgentProfileService.java` | prontidão `NO_MAIL`; Eva nasce `SO_EM_FLUXOS` |
| `automation/ai/application/service/AgentRoutingService.java` | ignora agente `EMAIL` |
| `automation/ai/application/email/EmailDraft.java` | record `(subject, body)` |
| `automation/ai/application/email/EmailContext.java` | record do contexto do destinatário |
| `automation/ai/application/email/EmailContextReader.java` | lê contato, negócio, mensagens e catálogo (JDBC) |
| `automation/ai/application/email/AiEmailWriter.java` | prompt + chamada da IA + parse do JSON |
| `automation/ai/application/email/EmailUnsubscribeTokens.java` | gera/valida token HMAC |
| `automation/ai/application/email/AiEmailService.java` | escrever + HTML + bloqueios + enviar (API usada por campanha e workflow) |
| `automation/ai/web/PublicEmailUnsubscribeController.java` | `POST /api/v1/public/email/unsubscribe` |
| `masterdata/company/mail/CompanyMailService.java` | `sendMarketing(...)` e `MailNotConfiguredException` |
| `automation/campaign/...` | canal E-mail, público por e-mail, disparador, amostras |
| `automation/workflow/...` | ação `SEND_AI_EMAIL`, `AiEmailFollowUpRepository`, scanner, amostra, trava de ativar |
| `shared/security/config/SecurityConfig.java` | permitAll da rota pública |
| `docker/nginx/crm.conf` | bloco `/api/v1/public/email/` |

Frontend (`frontend-refine/src/...`): `features/automation/campaigns/*` (wizard com canal E-mail e amostras), `features/automation/workflows/*` (ação nova e amostra), `features/automation/agents/*` (categoria E-mail), `app/(public)/descadastro/page.tsx` (página pública).

---

### Task 1: Migration, categoria EMAIL e a Eva

**Files:**
- Create: `backend/src/main/resources/db/migration/V221__ai_email_agent.sql`
- Modify: `backend/src/main/java/com/becommerce/crm/automation/ai/domain/AgentProfile.java:38`
- Modify: `backend/src/main/java/com/becommerce/crm/automation/ai/application/template/AgentTemplateCatalog.java` (novo template no fim da lista `TEMPLATES`)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/ai/application/template/AgentTemplateIntents.java` (entrada `email_campanhas`)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/ai/application/service/AgentProfileService.java` (`readinessOf`, `cloneTemplate`)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/ai/application/service/AgentRoutingService.java` (`resolve`)
- Test: `backend/src/test/java/com/becommerce/crm/automation/ai/application/template/AgentTemplateCatalogTest.java`, `.../service/AgentProfileServiceTest.java`, `.../service/AgentRoutingServiceTest.java`

**Interfaces:**
- Produces: `AgentProfile.isEmailAgent()`; readiness code `"NO_MAIL"`; template code `"email_campanhas"`; tabela `ai_email_followups`; colunas `campaign_channels.agent_profile_id/objective/previewed_at`, `campaign_message_events.email_subject`, `contacts.email_opt_out_at`.

- [ ] **Step 1: Migration**

```sql
-- V221: agente de e-mail (Eva) em campanhas e follow-up de workflow.

-- Campanha por e-mail: agente redator e objetivo no lugar do modelo de mensagem.
ALTER TABLE campaign_channels
    ADD COLUMN agent_profile_id UUID REFERENCES agent_profiles(id) ON DELETE SET NULL,
    ADD COLUMN objective        VARCHAR(1000),
    ADD COLUMN previewed_at     TIMESTAMP,
    ALTER COLUMN template_id DROP NOT NULL;
ALTER TABLE campaign_channels
    ADD CONSTRAINT chk_campaign_channels_email_writer CHECK (
        (channel_type = 'EMAIL' AND agent_profile_id IS NOT NULL AND objective IS NOT NULL)
        OR (channel_type <> 'EMAIL' AND template_id IS NOT NULL));

ALTER TABLE campaign_message_events ADD COLUMN email_subject VARCHAR(200);

-- Descadastro de e-mail (o WhatsApp continua liberado).
ALTER TABLE contacts ADD COLUMN email_opt_out_at TIMESTAMP;

-- Follow-up por e-mail de negócio parado: um por (workflow, negócio, etapa).
CREATE TABLE ai_email_followups (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id       UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    workflow_id      UUID NOT NULL REFERENCES workflows(id) ON DELETE CASCADE,
    opportunity_id   UUID NOT NULL REFERENCES opportunities(id) ON DELETE CASCADE,
    stage_id         UUID NOT NULL,
    contact_id       UUID REFERENCES contacts(id) ON DELETE SET NULL,
    agent_profile_id UUID REFERENCES agent_profiles(id) ON DELETE SET NULL,
    objective        VARCHAR(1000) NOT NULL,
    sends            INT NOT NULL DEFAULT 0,
    max_sends        INT NOT NULL DEFAULT 2 CHECK (max_sends BETWEEN 1 AND 5),
    every_hours      INT NOT NULL DEFAULT 72 CHECK (every_hours BETWEEN 24 AND 336),
    next_at          TIMESTAMP NOT NULL,
    last_subject     VARCHAR(200),
    failures         INT NOT NULL DEFAULT 0,
    status           VARCHAR(20) NOT NULL DEFAULT 'ATIVO'
                     CONSTRAINT chk_ai_email_followups_status CHECK (status IN ('ATIVO', 'CONCLUIDO', 'PARADO')),
    stop_reason      VARCHAR(60),
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_ai_email_followups UNIQUE (workflow_id, opportunity_id, stage_id)
);
CREATE INDEX idx_ai_email_followups_due ON ai_email_followups (status, next_at);
CREATE INDEX idx_ai_email_followups_company ON ai_email_followups (company_id, workflow_id);

ALTER TABLE ai_email_followups ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_email_followups FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_email_followups
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON ai_email_followups TO crm_app;
```

Antes de salvar: `grep -rn "ai_email_followups\|email_opt_out_at\|chk_campaign_channels_email_writer" backend/src/main/resources/db/migration` deve voltar vazio (sem colisão), e `grep -n "template_id" backend/src/main/resources/db/migration/V057__campaign_channels.sql` confirma o nome da coluna.

O scanner (Task 7) roda sem tenant para achar os vencidos: ele lê as empresas com `SELECT DISTINCT company_id FROM ai_email_followups ...` **com o tenant de cada empresa já setado**? Não dá (RLS). Por isso, acrescentar à migration uma função `SECURITY DEFINER` só para listar empresas com follow-up vencido:

```sql
CREATE FUNCTION app.ai_email_followup_due_companies() RETURNS SETOF UUID
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
    SELECT DISTINCT company_id FROM ai_email_followups
     WHERE status = 'ATIVO' AND next_at <= CURRENT_TIMESTAMP
$$;
REVOKE ALL ON FUNCTION app.ai_email_followup_due_companies() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.ai_email_followup_due_companies() TO crm_app;
```

(Mesmo padrão de `app.knowledge_chunk_candidates` em `V216__ai_knowledge_chunks.sql:55-72`; conferir lá o dono/`SET search_path` usado e copiar igual.)

- [ ] **Step 2: Testes que falham**

Em `AgentTemplateCatalogTest`:

```java
@Test
void evaIsTheEmailWriter() {
    AgentTemplateCatalog.AgentTemplate eva = AgentTemplateCatalog.find("email_campanhas").orElseThrow();
    assertThat(eva.category()).isEqualTo("EMAIL");
    assertThat(eva.setup().agentName()).isEqualTo("Eva · E-mail");
    assertThat(eva.settings("SO_EM_FLUXOS").intents()).hasSizeGreaterThanOrEqualTo(3);
    assertThat(eva.setup().greeting()).isNull();
    assertThat(eva.setup().flags().canSchedule()).isFalse();
}
```

Ajustar o teste existente `everyTemplateComesConfiguredForItsOwnRole`: as contagens `hasSize(15)` viram `hasSize(16)`; se ele exigir saudação não vazia em todos, excluir `email_campanhas` dessa asserção (`all.stream().filter(t -> !"EMAIL".equals(t.category()))`).

Em `AgentProfileServiceTest` (seguir o setup dos testes de prontidão existentes, `grep -n "readiness" AgentProfileServiceTest.java`):

```java
@Test
void emailAgentNeedsTheCompanyMailNotAWhatsAppNumber() {
    // agente de categoria EMAIL, sem número vinculado, empresa sem SMTP
    // → bloqueador NO_MAIL pendente e NO_CHANNEL ausente
    Readiness r = service.readiness(companyId, emailAgentId);
    assertThat(r.blockers()).extracting(ReadinessItem::code).contains("NO_MAIL").doesNotContain("NO_CHANNEL");
    assertThat(r.blockers()).filteredOn(b -> b.code().equals("NO_MAIL")).allMatch(b -> !b.ok());
}
```

Em `AgentRoutingServiceTest`:

```java
@Test
void emailAgentNeverAnswersWhatsApp() {
    // agente padrão de categoria EMAIL e LIGADO → resolve devolve o base (legado)
    AgentConfig resolved = routing.resolve(base, companyId, channelId, conversationId);
    assertThat(resolved.getProfileId()).isNull();
}
```

- [ ] **Step 3: Rodar e ver falhar**

Run: `cd backend && mvn -q -o test -Dtest='AgentTemplateCatalogTest,AgentProfileServiceTest,AgentRoutingServiceTest'`
Expected: FAIL (`email_campanhas` não existe; `NO_MAIL` ausente).

- [ ] **Step 4: Implementar**

`AgentProfile.java`:

```java
public static final Set<String> CATEGORIES = Set.of("VENDAS", "AGENDA", "COBRANCA", "ATENDIMENTO", "POS_VENDA", "EMAIL");

/** Agente de e-mail: escreve em campanhas e workflows, nunca responde conversa. */
public boolean isEmailAgent() {
    return "EMAIL".equals(category);
}
```

`AgentRoutingService.resolve`: acrescentar `.filter(p -> !p.isEmailAgent())` logo depois de cada `active(...)`/`findDefault(...)` (as três fontes), antes de `on(...)`.

`AgentProfileService.readinessOf`: injetar `CompanyMailService` opcional (setter `@Autowired(required = false) setMail(CompanyMailService mail)`), e:

```java
boolean emailAgent = p.isEmailAgent();
boolean hasMail = mail == null || mail.isConfigured(companyId);
List<ReadinessItem> blockers = List.of(
        emailAgent
                ? new ReadinessItem("NO_MAIL", "Configure o e-mail da empresa (Configurações → E-mail)", hasMail)
                : new ReadinessItem("NO_CHANNEL", "Vincule um número de WhatsApp a este agente", hasChannel),
        new ReadinessItem("EMPTY_INSTRUCTIONS", "Escreva as instruções do agente", hasInstructions),
        new ReadinessItem("AI_DISABLED",
                "Ligue a IA e a auto-resposta na configuração geral do agente", aiEnabled));
```

Para o agente de e-mail, o item recomendado `NO_GREETING` não se aplica: na lista de recomendações, usar `emailAgent || notBlank(s.greetingMessage())`.

`AgentProfileService.cloneTemplate`: o status inicial vira `t.category().equals("EMAIL") ? SO_EM_FLUXOS : (first ? LIGADO : RASCUNHO)` (ler o método atual e trocar só a escolha do status).

`AgentTemplateCatalog`: nova entrada (copiar a forma de uma existente, por exemplo `pos_venda_csat`, `grep -n "pos_venda_csat" -A33`):

```java
template("email_campanhas", "E-mail: campanhas e follow-up", "EMAIL",
        "Eva escreve um e-mail por pessoa nas campanhas e no follow-up de negócios parados.",
        "PESSOAS", "pessoa-eva",
        "Você é a Eva, redatora comercial de {{empresa}}. Escreve e-mails curtos, pessoais e úteis.",
        "Fazer a pessoa dar o próximo passo pedido no objetivo, com um único pedido de ação.",
        "Amigável e profissional",
        """
        ## Objetivo
        Escrever um e-mail para uma pessoa, seguindo o objetivo informado.

        ## Passo a passo
        1. Leia o objetivo, o negócio e as últimas mensagens da pessoa.
        2. Escolha um assunto específico de até 60 caracteres (sem "Re:" e sem caixa alta).
        3. Escreva até 150 palavras: cumprimento pelo primeiro nome, o motivo do contato ligado ao que a
           pessoa já conversou, um único pedido de ação e a despedida com o nome da empresa.

        ## Como responder
        - Responda só com JSON: {"assunto": "...", "corpo": "..."}. Corpo em texto puro, parágrafos
          separados por linha em branco, sem HTML e sem markdown.
        - Preço, prazo e condição só se estiverem no catálogo ou no objetivo.
        - Não prometa o que não está escrito; não invente nomes de produtos.

        ## Quando passar para a equipe
        Nunca: você só escreve o e-mail. Se faltar dado para o objetivo, escreva um convite para conversar.
        """,
        List.of(), List.of(), List.of(), List.of(), List.of(), null,
        setup("Eva · E-mail", null, flags(false, false), List.of("VENDAS", "CRM"), COMMON_LIMITS))
```

(Os nomes exatos dos parâmetros de `template(...)` e de `setup(...)` estão em `AgentTemplateCatalog.java:639-650`; respeitar a ordem de lá. O avatar `pessoa-eva` precisa existir em `frontend-refine/src/features/automation/agents/components/avatars.ts`; se não existir, usar um avatar livre da categoria PESSOAS que nenhum outro template usa e checar com o teste de avatares únicos.)

`AgentTemplateIntents`: nova entrada.

```java
Map.entry("email_campanhas", List.of(
        intent("Convite de campanha", "Quando o objetivo é divulgar uma oferta, novidade ou data",
                List.of("Kit de fim de ano com 10% até 15/12", "Novos temas de lembrancinhas"),
                "Liga a oferta ao que a pessoa já comprou ou perguntou e pede uma resposta simples"),
        intent("Follow-up de orçamento", "Quando o negócio está parado em orçamento ou negociação",
                List.of("Retomar orçamento enviado", "Cliente sumiu depois da proposta"),
                "Lembra o que foi orçado, pergunta se ficou alguma dúvida e oferece ajustar"),
        intent("Pós-venda", "Quando o objetivo é agradecer, pedir avaliação ou indicar",
                List.of("Pedir avaliação no Google", "Agradecer a compra"),
                "Agradece pelo nome do produto e faz um único pedido")))
```

- [ ] **Step 5: Rodar e ver passar**

Run: `cd backend && mvn -q -o test -Dtest='AgentTemplateCatalogTest,AgentProfileServiceTest,AgentRoutingServiceTest'`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/resources/db/migration/V221__ai_email_agent.sql backend/src/main/java/com/becommerce/crm/automation/ai backend/src/test/java/com/becommerce/crm/automation/ai
git commit -m "feat(ia): agente de e-mail (Eva), categoria EMAIL e V221"
```

---

### Task 2: Descadastro (token, rota pública, página)

**Files:**
- Create: `backend/src/main/java/com/becommerce/crm/automation/ai/application/email/EmailUnsubscribeTokens.java`
- Create: `backend/src/main/java/com/becommerce/crm/automation/ai/web/PublicEmailUnsubscribeController.java`
- Modify: `backend/src/main/java/com/becommerce/crm/shared/security/config/SecurityConfig.java:89` (permitAll)
- Modify: `docker/nginx/crm.conf` (bloco igual ao de `/api/v1/public/forms/`, linha ~184)
- Create: `frontend-refine/src/app/(public)/descadastro/page.tsx` (conferir o grupo de rotas públicas com `ls frontend-refine/src/app` e usar o mesmo das páginas de formulário público)
- Test: `backend/src/test/java/com/becommerce/crm/automation/ai/application/email/EmailUnsubscribeTokensTest.java`, `backend/src/test/java/com/becommerce/crm/automation/ai/web/PublicEmailUnsubscribeControllerTest.java`, `frontend-refine/src/__tests__/app/descadastro.test.tsx`

**Interfaces:**
- Produces: `EmailUnsubscribeTokens.token(UUID companyId, UUID contactId): String`, `EmailUnsubscribeTokens.parse(String token): Optional<Target>` com `record Target(UUID companyId, UUID contactId)`; `EmailUnsubscribeTokens.link(UUID companyId, UUID contactId): String` (URL completa `<frontend-base-url>/descadastro?t=<token>`).

- [ ] **Step 1: Teste do token**

```java
class EmailUnsubscribeTokensTest {
    private final EmailUnsubscribeTokens tokens = new EmailUnsubscribeTokens("segredo-teste", "https://app.test");

    @Test
    void roundTrip() {
        UUID c = UUID.randomUUID(), p = UUID.randomUUID();
        String t = tokens.token(c, p);
        assertThat(tokens.parse(t)).contains(new EmailUnsubscribeTokens.Target(c, p));
        assertThat(tokens.link(c, p)).isEqualTo("https://app.test/descadastro?t=" + t);
    }

    @Test
    void rejectsTamperedOrGarbage() {
        String t = tokens.token(UUID.randomUUID(), UUID.randomUUID());
        assertThat(tokens.parse(t.substring(0, t.length() - 2) + "xx")).isEmpty();
        assertThat(tokens.parse("lixo")).isEmpty();
        assertThat(tokens.parse(null)).isEmpty();
    }

    @Test
    void otherSecretDoesNotValidate() {
        String t = tokens.token(UUID.randomUUID(), UUID.randomUUID());
        assertThat(new EmailUnsubscribeTokens("outro", "https://app.test").parse(t)).isEmpty();
    }
}
```

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd backend && mvn -q -o test -Dtest=EmailUnsubscribeTokensTest` → FAIL (classe não existe).

- [ ] **Step 3: Implementar o token**

```java
package com.becommerce.crm.automation.ai.application.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/** Link "não quero mais receber": empresa + contato assinados com HMAC (sem tabela, sem validade). */
@Component
public class EmailUnsubscribeTokens {

    public record Target(UUID companyId, UUID contactId) {
    }

    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();
    private static final String DEV_SECRET = "crm-dev-email-unsubscribe";

    private final byte[] secret;
    private final String baseUrl;

    public EmailUnsubscribeTokens(@Value("${app.security.secret-key:}") String secret,
                                  @Value("${app.mail.frontend-base-url:}") String baseUrl) {
        this.secret = (secret == null || secret.isBlank() ? DEV_SECRET : secret).getBytes(StandardCharsets.UTF_8);
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
    }

    public String token(UUID companyId, UUID contactId) {
        String payload = ENC.encodeToString((companyId + ":" + contactId).getBytes(StandardCharsets.UTF_8));
        return payload + "." + ENC.encodeToString(sign(payload));
    }

    public String link(UUID companyId, UUID contactId) {
        return baseUrl + "/descadastro?t=" + token(companyId, contactId);
    }

    public Optional<Target> parse(String token) {
        if (token == null) {
            return Optional.empty();
        }
        int dot = token.indexOf('.');
        if (dot <= 0) {
            return Optional.empty();
        }
        try {
            String payload = token.substring(0, dot);
            byte[] given = DEC.decode(token.substring(dot + 1));
            if (!MessageDigest.isEqual(given, sign(payload))) {
                return Optional.empty();
            }
            String[] ids = new String(DEC.decode(payload), StandardCharsets.UTF_8).split(":");
            return ids.length == 2
                    ? Optional.of(new Target(UUID.fromString(ids[0]), UUID.fromString(ids[1])))
                    : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(("email-unsubscribe:" + payload).getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("HMAC indisponível", e);
        }
    }
}
```

- [ ] **Step 4: Teste do controller**

Seguir o padrão de um controller público existente (`grep -rln "public/forms" backend/src/test` para achar um teste de controller público com `@WebMvcTest` ou standalone MockMvc):

```java
@Test
void validTokenMarksOptOutAndIsIdempotent() throws Exception {
    when(tokens.parse("ok")).thenReturn(Optional.of(new EmailUnsubscribeTokens.Target(companyId, contactId)));
    mvc.perform(post("/api/v1/public/email/unsubscribe").contentType(APPLICATION_JSON).content("{\"token\":\"ok\"}"))
            .andExpect(status().isNoContent());
    mvc.perform(post("/api/v1/public/email/unsubscribe").contentType(APPLICATION_JSON).content("{\"token\":\"ok\"}"))
            .andExpect(status().isNoContent());
    verify(jdbc, times(2)).update(contains("email_opt_out_at = COALESCE(email_opt_out_at"), any(Map.class));
}

@Test
void invalidTokenIs400() throws Exception {
    when(tokens.parse("x")).thenReturn(Optional.empty());
    mvc.perform(post("/api/v1/public/email/unsubscribe").contentType(APPLICATION_JSON).content("{\"token\":\"x\"}"))
            .andExpect(status().isBadRequest());
}
```

- [ ] **Step 5: Implementar o controller**

```java
package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.email.EmailUnsubscribeTokens;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/** Link do rodapé dos e-mails: a pessoa deixa de receber e-mails da empresa (WhatsApp continua). */
@RestController
public class PublicEmailUnsubscribeController {

    public record UnsubscribeRequest(String token) {
    }

    private final EmailUnsubscribeTokens tokens;
    private final NamedParameterJdbcTemplate jdbc;

    public PublicEmailUnsubscribeController(EmailUnsubscribeTokens tokens, NamedParameterJdbcTemplate jdbc) {
        this.tokens = tokens;
        this.jdbc = jdbc;
    }

    @PostMapping("/api/v1/public/email/unsubscribe")
    public ResponseEntity<Void> unsubscribe(@RequestBody UnsubscribeRequest request) {
        EmailUnsubscribeTokens.Target target = tokens.parse(request == null ? null : request.token())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link inválido."));
        try {
            TenantContext.setCompanyId(target.companyId());
            jdbc.update("""
                    UPDATE contacts SET email_opt_out_at = COALESCE(email_opt_out_at, CURRENT_TIMESTAMP)
                     WHERE company_id = :c AND id = :id""",
                    Map.of("c", target.companyId(), "id", target.contactId()));
        } finally {
            TenantContext.clear();
        }
        return ResponseEntity.noContent().build();
    }
}
```

`SecurityConfig`: depois da linha de `/api/v1/public/trichology/**`:

```java
.requestMatchers(HttpMethod.POST, "/api/v1/public/email/unsubscribe").permitAll()
```

`docker/nginx/crm.conf`, depois do bloco `/api/v1/public/trichology/`:

```nginx
    # Descadastro do e-mail (sem sessao): link do rodape dos e-mails da Eva.
    location ^~ /api/v1/public/email/ {
        access_log off;
        client_max_body_size 16k;
        proxy_pass http://127.0.0.1:8081;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
```

(O nginx do host não é aplicado pelo deploy: depois do merge, copiar o bloco para o nginx da VPS e recarregar — registrar no PR.)

- [ ] **Step 6: Página pública**

Teste `frontend-refine/src/__tests__/app/descadastro.test.tsx`:

```tsx
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import UnsubscribePage from "@/app/(public)/descadastro/page";

const search = new URLSearchParams("t=abc");
vi.mock("next/navigation", () => ({ useSearchParams: () => search }));

beforeEach(() => {
  global.fetch = vi.fn();
});

describe("descadastro", () => {
  it("confirma quando o link é válido", async () => {
    (global.fetch as ReturnType<typeof vi.fn>).mockResolvedValue({ ok: true, status: 204 });
    render(<UnsubscribePage />);
    await waitFor(() => expect(screen.getByText(/não vai mais receber/)).toBeTruthy());
    expect(global.fetch).toHaveBeenCalledWith(
      "/api/v1/public/email/unsubscribe",
      expect.objectContaining({ method: "POST" }),
    );
  });

  it("explica quando o link é inválido", async () => {
    (global.fetch as ReturnType<typeof vi.fn>).mockResolvedValue({ ok: false, status: 400 });
    render(<UnsubscribePage />);
    await waitFor(() => expect(screen.getByText(/link não é válido/)).toBeTruthy());
  });
});
```

Página:

```tsx
"use client";

import { useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";

type State = "loading" | "done" | "invalid";

/** Link "não quero mais receber" dos e-mails: chama a rota pública e confirma. */
export default function UnsubscribePage() {
  const token = useSearchParams().get("t");
  const [state, setState] = useState<State>("loading");

  useEffect(() => {
    if (!token) {
      setState("invalid");
      return;
    }
    fetch("/api/v1/public/email/unsubscribe", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ token }),
    })
      .then((r) => setState(r.ok ? "done" : "invalid"))
      .catch(() => setState("invalid"));
  }, [token]);

  return (
    <main className="mx-auto flex min-h-screen max-w-md flex-col justify-center gap-3 p-6 text-center">
      {state === "loading" && <p className="text-muted-foreground">Confirmando…</p>}
      {state === "done" && (
        <>
          <h1 className="text-xl font-semibold">Pronto</h1>
          <p>Você não vai mais receber nossos e-mails.</p>
        </>
      )}
      {state === "invalid" && (
        <>
          <h1 className="text-xl font-semibold">Não deu certo</h1>
          <p>Este link não é válido. Responda o e-mail pedindo para sair da lista.</p>
        </>
      )}
    </main>
  );
}
```

Conferir se a rota `/descadastro` precisa entrar na lista de rotas públicas do middleware do front (`grep -rn "public" frontend-refine/src/middleware.ts`) e acrescentar igual às de formulário.

- [ ] **Step 7: Rodar e commit**

Run: `cd backend && mvn -q -o test -Dtest='EmailUnsubscribeTokensTest,PublicEmailUnsubscribeControllerTest'` → PASS.
Run: `cd frontend-refine && npx vitest run src/__tests__/app/descadastro.test.tsx` → PASS; prettier nos arquivos tocados.

```bash
git add backend/src/main/java/com/becommerce/crm/automation/ai/application/email/EmailUnsubscribeTokens.java backend/src/main/java/com/becommerce/crm/automation/ai/web/PublicEmailUnsubscribeController.java backend/src/main/java/com/becommerce/crm/shared/security/config/SecurityConfig.java docker/nginx/crm.conf frontend-refine/src backend/src/test
git commit -m "feat(email): descadastro por link assinado e página pública"
```

---

### Task 3: Redator da IA (contexto + prompt + JSON)

**Files:**
- Create: `backend/src/main/java/com/becommerce/crm/automation/ai/application/email/EmailDraft.java`
- Create: `backend/src/main/java/com/becommerce/crm/automation/ai/application/email/EmailContext.java`
- Create: `backend/src/main/java/com/becommerce/crm/automation/ai/application/email/EmailContextReader.java`
- Create: `backend/src/main/java/com/becommerce/crm/automation/ai/application/email/AiEmailWriter.java`
- Create: `backend/src/main/java/com/becommerce/crm/automation/ai/application/email/EmailDraftException.java`
- Test: `backend/src/test/java/com/becommerce/crm/automation/ai/application/email/AiEmailWriterTest.java`

**Interfaces:**
- Consumes: `AgentProfileRepository.findById(companyId, id)`, `AgentSettingsRepository.find(companyId, id)`, `AgentConfigRepository.findByCompanyId`, `AgentProfile.applyTo(AgentConfig, String)`, `AgentGuardrails.apply(AgentConfig, AgentSettings)`, `AiChatFailover.chat(ChatRequest)`.
- Produces:
  - `record EmailDraft(String subject, String body)`
  - `record EmailContext(String firstName, String fullName, String email, String companyName, String opportunity, List<String> recentMessages, List<String> catalog, String previousSubject)`
  - `EmailContextReader.read(UUID companyId, UUID contactId, UUID opportunityId): EmailContext` (lança `EmailDraftException` se o contato não existir)
  - `EmailContextReader.sample(UUID companyId): EmailContext` (Maria (exemplo))
  - `AiEmailWriter.write(UUID companyId, UUID agentProfileId, String objective, EmailContext ctx): EmailDraft`
  - `AiEmailWriter.parse(String content): EmailDraft` (static, package-private para teste)

- [ ] **Step 1: Testes que falham**

```java
class AiEmailWriterTest {

    @Test
    void parsesPlainAndFencedJson() {
        assertThat(AiEmailWriter.parse("{\"assunto\":\"Oi\",\"corpo\":\"Texto\"}"))
                .isEqualTo(new EmailDraft("Oi", "Texto"));
        assertThat(AiEmailWriter.parse("```json\n{\"assunto\":\"Oi\",\"corpo\":\"Texto\"}\n```"))
                .isEqualTo(new EmailDraft("Oi", "Texto"));
    }

    @Test
    void missingFieldsOrGarbageFail() {
        assertThatThrownBy(() -> AiEmailWriter.parse("{\"assunto\":\"Oi\"}")).isInstanceOf(EmailDraftException.class);
        assertThatThrownBy(() -> AiEmailWriter.parse("não é json")).isInstanceOf(EmailDraftException.class);
        assertThatThrownBy(() -> AiEmailWriter.parse(null)).isInstanceOf(EmailDraftException.class);
    }

    @Test
    void cutsLongSubjectAndBody() {
        String longSubject = "a".repeat(300);
        String longBody = "b".repeat(9000);
        EmailDraft d = AiEmailWriter.parse("{\"assunto\":\"" + longSubject + "\",\"corpo\":\"" + longBody + "\"}");
        assertThat(d.subject()).hasSize(120);
        assertThat(d.body()).hasSize(4000);
    }

    @Test
    void promptCarriesObjectiveContextAndRules() {
        AiChatFailover ai = mock(AiChatFailover.class);
        when(ai.chat(any())).thenReturn(new AiProvider.ChatResult("{\"assunto\":\"A\",\"corpo\":\"B\"}", List.of()));
        AiEmailWriter writer = new AiEmailWriter(profiles, settings, agentConfigs, ai); // mocks do setup
        EmailContext ctx = new EmailContext("Raquel", "Raquel Alves", "r@x.com", "Praia Clube",
                "Kit fim de ano · Orçamento enviado · R$ 1.200,00", List.of("cliente: quero 80 kits"),
                List.of("Chaveiro 3D · R$ 12,00"), null);

        writer.write(companyId, agentId, "Retomar o orçamento", ctx);

        ArgumentCaptor<AiProvider.ChatRequest> req = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(ai).chat(req.capture());
        String all = req.getValue().messages().stream().map(AiProvider.ChatMessage::content)
                .collect(java.util.stream.Collectors.joining("\n"));
        assertThat(all).contains("Retomar o orçamento", "Raquel", "Orçamento enviado", "quero 80 kits",
                "Chaveiro 3D", "[INVIOLÁVEL]", "\"assunto\"");
    }
}
```

(O setup cria mocks de `AgentProfileRepository`, `AgentSettingsRepository` e `AgentConfigRepository`, devolvendo um `AgentProfile` de categoria `EMAIL` com persona e instruções, `AgentSettings.defaults("SO_EM_FLUXOS")` e `AgentConfig.create(companyId, true, true, "prompt", "gpt-4o-mini", 0.5, 800, 0, 4000)` — copiar a construção de `AgentProfile` de `AgentProfileServiceTest`.)

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd backend && mvn -q -o test -Dtest=AiEmailWriterTest` → FAIL (classes não existem).

- [ ] **Step 3: Implementar**

`EmailDraft.java`:

```java
package com.becommerce.crm.automation.ai.application.email;

/** Assunto e corpo (texto puro, parágrafos separados por linha em branco). */
public record EmailDraft(String subject, String body) {
}
```

`EmailDraftException.java`:

```java
package com.becommerce.crm.automation.ai.application.email;

/** A IA não devolveu um e-mail utilizável (ou faltou dado para escrever). */
public class EmailDraftException extends RuntimeException {
    public EmailDraftException(String message) {
        super(message);
    }
}
```

`EmailContext.java`:

```java
package com.becommerce.crm.automation.ai.application.email;

import java.util.List;

/** Tudo que a Eva sabe da pessoa ao escrever. {@code previousSubject} só no follow-up. */
public record EmailContext(String firstName, String fullName, String email, String companyName,
                           String opportunity, List<String> recentMessages, List<String> catalog,
                           String previousSubject) {

    public EmailContext {
        recentMessages = recentMessages == null ? List.of() : List.copyOf(recentMessages);
        catalog = catalog == null ? List.of() : List.copyOf(catalog);
    }

    public EmailContext withPreviousSubject(String subject) {
        return new EmailContext(firstName, fullName, email, companyName, opportunity, recentMessages, catalog, subject);
    }
}
```

`EmailContextReader.java` (JDBC; roda com o tenant já setado por quem chama):

```java
package com.becommerce.crm.automation.ai.application.email;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lê contato, negócio, últimas mensagens do WhatsApp e catálogo para o e-mail. Tenant já setado. */
@Component
public class EmailContextReader {

    static final int MESSAGES = 10;
    static final int CATALOG = 20;

    private final NamedParameterJdbcTemplate jdbc;

    public EmailContextReader(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public EmailContext read(UUID companyId, UUID contactId, UUID opportunityId) {
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("c", companyId).addValue("id", contactId)
                .addValue("opp", opportunityId);
        List<String[]> person = jdbc.query("""
                SELECT c.first_name, TRIM(CONCAT_WS(' ', c.first_name, c.last_name)) AS full_name, c.email
                  FROM contacts c WHERE c.company_id = :c AND c.id = :id AND c.deleted_at IS NULL""", p,
                (rs, n) -> new String[] {rs.getString(1), rs.getString(2), rs.getString(3)});
        if (person.isEmpty()) {
            throw new EmailDraftException("Contato não encontrado.");
        }
        String company = jdbc.query("""
                SELECT COALESCE(NULLIF(trading_name, ''), legal_name) FROM companies WHERE id = :c""", p,
                (rs, n) -> rs.getString(1)).stream().findFirst().orElse(null);
        String opportunity = jdbc.query("""
                SELECT o.title || ' · ' || s.name || COALESCE(' · R$ ' || to_char(o.value, 'FM999G999G990D00'), '')
                  FROM opportunities o JOIN stages s ON s.id = o.stage_id
                 WHERE o.company_id = :c
                   AND (o.id = :opp OR (CAST(:opp AS uuid) IS NULL AND o.contact_id = :id AND o.status = 'OPEN'))
                 ORDER BY o.updated_at DESC LIMIT 1""", p, (rs, n) -> rs.getString(1))
                .stream().findFirst().orElse(null);
        List<String> messages = new ArrayList<>(jdbc.query("""
                SELECT CASE WHEN m.direction = 'INBOUND' THEN 'cliente: ' ELSE 'empresa: ' END || m.body
                  FROM omnichannel_messages m
                  JOIN omnichannel_conversations cv ON cv.id = m.conversation_id
                 WHERE cv.company_id = :c AND cv.contact_id = :id AND m.body IS NOT NULL AND m.body <> ''
                 ORDER BY m.created_at DESC LIMIT %d""".formatted(MESSAGES), p, (rs, n) -> rs.getString(1)));
        Collections.reverse(messages);
        List<String> catalog = jdbc.query("""
                SELECT name || COALESCE(' · R$ ' || to_char(price, 'FM999G999G990D00'), '')
                       || COALESCE(' · ' || LEFT(description, 120), '')
                  FROM catalog_items WHERE company_id = :c AND active ORDER BY name LIMIT %d""".formatted(CATALOG),
                p, (rs, n) -> rs.getString(1));
        String[] r = person.get(0);
        return new EmailContext(r[0], r[1], r[2], company, opportunity, messages, catalog, null);
    }

    /** Amostra sem cliente real: mostra o tom e o formato. */
    public EmailContext sample(UUID companyId) {
        String company = jdbc.query("SELECT COALESCE(NULLIF(trading_name, ''), legal_name) FROM companies WHERE id = :c",
                Map.of("c", companyId), (rs, n) -> rs.getString(1)).stream().findFirst().orElse(null);
        return new EmailContext("Maria", "Maria (exemplo)", "maria@exemplo.com", company,
                "Pedido de exemplo · Orçamento enviado", List.of("cliente: queria saber o valor"), List.of(), null);
    }
}
```

Antes de rodar, conferir os nomes de coluna: `grep -n "CREATE TABLE catalog_items" -A25 backend/src/main/resources/db/migration/*.sql` (`name`, `price`, `description`, `active`), `opportunities.title`/`value` (`V017__pipeline_tables.sql`) e `companies.trading_name`/`legal_name`. Ajustar o SQL ao que estiver lá.

`AiEmailWriter.java`:

```java
package com.becommerce.crm.automation.ai.application.email;

import com.becommerce.crm.automation.ai.application.guardrail.AgentGuardrails;
import com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.service.AiChatFailover;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/** A Eva escreve assunto e corpo para uma pessoa, com as regras do agente escolhido. */
@Service
public class AiEmailWriter {

    static final int MAX_SUBJECT = 120;
    static final int MAX_BODY = 4000;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final AgentProfileRepository profiles;
    private final AgentSettingsRepository settings;
    private final AgentConfigRepository agentConfigs;
    private final AiChatFailover ai;

    public AiEmailWriter(AgentProfileRepository profiles, AgentSettingsRepository settings,
                         AgentConfigRepository agentConfigs, AiChatFailover ai) {
        this.profiles = profiles;
        this.settings = settings;
        this.agentConfigs = agentConfigs;
        this.ai = ai;
    }

    public EmailDraft write(UUID companyId, UUID agentProfileId, String objective, EmailContext ctx) {
        AgentProfile profile = profiles.findById(companyId, agentProfileId)
                .orElseThrow(() -> new EmailDraftException("Agente de e-mail não encontrado."));
        AgentConfig base = agentConfigs.findByCompanyId(companyId).orElseGet(() ->
                AgentConfig.create(companyId, true, true, null, null, null, null, 0, 4000));
        AgentSettings s = settings.find(companyId, agentProfileId)
                .orElse(AgentSettings.defaults(AgentSettings.SO_EM_FLUXOS));
        AgentConfig config = AgentGuardrails.apply(profile.applyTo(base, null), s);

        List<AiProvider.ChatMessage> messages = List.of(
                new AiProvider.ChatMessage("system", system(config, ctx)),
                new AiProvider.ChatMessage("user", user(objective, ctx)));
        AiProvider.ChatResult result = ai.chat(new AiProvider.ChatRequest(companyId, null, messages, List.of())
                .withParams(new AiProvider.GenerationParams(config.getModel(), config.getTemperature(), 900, null))
                .withUsage(AiUsageSource.AGENT, "agent.email", agentProfileId.toString()));
        return parse(result == null ? null : result.content());
    }

    static String system(AgentConfig config, EmailContext ctx) {
        StringBuilder b = new StringBuilder();
        b.append(AgentTemplateCatalog.fillCompany(config.getSystemPrompt(), ctx.companyName())).append("\n\n");
        b.append("Regras:\n");
        config.getBehavior().rules().forEach(r -> b.append("- ").append(r).append('\n'));
        b.append("\nResponda só com JSON: {\"assunto\": \"...\", \"corpo\": \"...\"}. ")
                .append("Corpo em texto puro, sem HTML nem markdown, parágrafos separados por linha em branco.");
        return b.toString();
    }

    static String user(String objective, EmailContext ctx) {
        StringBuilder b = new StringBuilder("Objetivo do e-mail: ").append(objective).append("\n\n");
        b.append("Pessoa: ").append(ctx.fullName()).append(" (chame de ").append(ctx.firstName()).append(")\n");
        b.append("Empresa que envia: ").append(ctx.companyName() == null ? "nossa empresa" : ctx.companyName()).append('\n');
        if (ctx.opportunity() != null) {
            b.append("Negócio: ").append(ctx.opportunity()).append('\n');
        }
        if (!ctx.recentMessages().isEmpty()) {
            b.append("\nÚltimas mensagens no WhatsApp:\n");
            ctx.recentMessages().forEach(m -> b.append("- ").append(m).append('\n'));
        }
        if (!ctx.catalog().isEmpty()) {
            b.append("\nCatálogo (única fonte de preço):\n");
            ctx.catalog().forEach(c -> b.append("- ").append(c).append('\n'));
        }
        if (ctx.previousSubject() != null) {
            b.append("\nJá enviamos um e-mail com o assunto \"").append(ctx.previousSubject())
                    .append("\" e não tivemos resposta: não repita o texto, retome com outra abordagem.\n");
        }
        return b.toString();
    }

    static EmailDraft parse(String content) {
        if (content == null || content.isBlank()) {
            throw new EmailDraftException("A IA não devolveu o e-mail.");
        }
        String json = content.strip();
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new EmailDraftException("A IA não devolveu o e-mail no formato esperado.");
        }
        try {
            JsonNode node = JSON.readTree(json.substring(start, end + 1));
            String subject = text(node, "assunto");
            String body = text(node, "corpo");
            if (subject == null || body == null) {
                throw new EmailDraftException("A IA devolveu o e-mail sem assunto ou sem corpo.");
            }
            return new EmailDraft(cut(subject, MAX_SUBJECT), cut(body, MAX_BODY));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new EmailDraftException("A IA não devolveu o e-mail no formato esperado.");
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() || v.asText().isBlank() ? null : v.asText().strip();
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
```

(`AgentConfig.getSystemPrompt()` e `getBehavior().rules()` existem — ver `AgentGuardrails.apply`. Se o prompt montado do agente estiver em outro getter, usar o mesmo que `AgentContextRenderer.render` usa para o system prompt: `grep -n "getSystemPrompt\|identity" backend/src/main/java/com/becommerce/crm/automation/ai/application/agent/AgentContextRenderer.java`.)

- [ ] **Step 4: Rodar e ver passar**

Run: `cd backend && mvn -q -o test -Dtest=AiEmailWriterTest` → PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/becommerce/crm/automation/ai/application/email backend/src/test/java/com/becommerce/crm/automation/ai/application/email/AiEmailWriterTest.java
git commit -m "feat(email): Eva escreve assunto e corpo por pessoa"
```

---

### Task 4: Envio (SMTP de marketing + bloqueios + HTML)

**Files:**
- Modify: `backend/src/main/java/com/becommerce/crm/masterdata/company/mail/CompanyMailService.java` (método `sendMarketing` + exceção)
- Create: `backend/src/main/java/com/becommerce/crm/masterdata/company/mail/MailNotConfiguredException.java`
- Create: `backend/src/main/java/com/becommerce/crm/automation/ai/application/email/AiEmailService.java`
- Test: `backend/src/test/java/com/becommerce/crm/automation/ai/application/email/AiEmailServiceTest.java`

**Interfaces:**
- Consumes: Task 2 `EmailUnsubscribeTokens.link`, Task 3 `EmailContextReader`, `AiEmailWriter`, `EmailDraft`, `EmailContext`; `MessagingConsentPolicy.blocked(companyId, contactId, phone)`.
- Produces:
  - `CompanyMailService.sendMarketing(UUID companyId, String to, String subject, String html, String unsubscribeUrl)` — lança `MailNotConfiguredException`.
  - `AiEmailService.blockedReason(UUID companyId, UUID contactId): Optional<String>` (sem e-mail, descadastrado, consentimento recusado, empresa sem SMTP)
  - `AiEmailService.draft(UUID companyId, UUID agentProfileId, String objective, UUID contactId, UUID opportunityId, String previousSubject): EmailDraft`
  - `AiEmailService.sample(UUID companyId, UUID agentProfileId, String objective, UUID contactIdOrNull, UUID opportunityIdOrNull): Sample` com `record Sample(String contactName, String subject, String body)`
  - `AiEmailService.send(UUID companyId, UUID contactId, EmailDraft draft): void` — confere `blockedReason`, monta HTML, envia; lança `EmailBlockedException(reason)` (nova, mesmo pacote) quando bloqueado.
  - `AiEmailService.html(String body, String companyName, String unsubscribeUrl): String` (static)

- [ ] **Step 1: Testes que falham**

```java
class AiEmailServiceTest {

    @Test
    void htmlEscapesTheAiTextAndAddsTheUnsubscribeFooter() {
        String html = AiEmailService.html("Oi <b>Raquel</b>\n\nSegundo parágrafo", "Praia Clube", "https://x/descadastro?t=1");
        assertThat(html).contains("Oi &lt;b&gt;Raquel&lt;/b&gt;").contains("<p>Segundo parágrafo</p>")
                .contains("https://x/descadastro?t=1").contains("Praia Clube");
    }

    @Test
    void blockedWhenNoEmailOptedOutDeniedOrNoSmtp() {
        // contato sem e-mail → "Contato sem e-mail."
        // email_opt_out_at preenchido → "O contato pediu para não receber e-mails."
        // consentPolicy.blocked(...) presente → a mensagem dela
        // mail.isConfigured(companyId) == false → "Configure o e-mail da empresa."
    }

    @Test
    void sendGoesThroughCompanyMailWithFooterLink() {
        when(tokens.link(companyId, contactId)).thenReturn("https://x/descadastro?t=abc");
        service.send(companyId, contactId, new EmailDraft("Assunto", "Corpo"));
        verify(mail).sendMarketing(eq(companyId), eq("r@x.com"), eq("Assunto"),
                contains("https://x/descadastro?t=abc"), eq("https://x/descadastro?t=abc"));
    }

    @Test
    void blockedSendThrowsAndDoesNotCallSmtp() {
        // contato descadastrado → assertThrows(EmailBlockedException.class, ...) e verify(mail, never()).sendMarketing(...)
    }
}
```

Escrever os quatro cenários do segundo teste por extenso, um `assertThat(service.blockedReason(companyId, contactId)).contains("...")` por cenário, com o `jdbc` mockado devolvendo `(email, email_opt_out_at, phone)` para o contato.

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd backend && mvn -q -o test -Dtest=AiEmailServiceTest` → FAIL.

- [ ] **Step 3: Implementar**

`MailNotConfiguredException.java`:

```java
package com.becommerce.crm.masterdata.company.mail;

/** A empresa não configurou a conta de e-mail. */
public class MailNotConfiguredException extends RuntimeException {
    public MailNotConfiguredException() {
        super("Configure o e-mail da empresa.");
    }
}
```

`CompanyMailService.sendMarketing` (perto de `sendInvitation`; usa o `send(settings, to, subject, html, from)` privado; ver a assinatura da sobrecarga em `CompanyMailService.java:310-345` — se ela não aceitar cabeçalhos extras, acrescentar uma sobrecarga privada com `Map<String, String> headers` aplicados por `message.addHeader` antes do envio):

```java
/** E-mail de campanha/follow-up pela conta da empresa, com List-Unsubscribe. */
public void sendMarketing(UUID companyId, String to, String subject, String html, String unsubscribeUrl) {
    CompanyMailSettingsJpaEntity settings = find(companyId).orElseThrow(MailNotConfiguredException::new);
    String from = blank(settings.getSenderName()) ? null : settings.getSenderName();
    send(settings, to, subject, html, from,
            Map.of("List-Unsubscribe", "<" + unsubscribeUrl + ">"));
}
```

`AiEmailService.java`:

```java
package com.becommerce.crm.automation.ai.application.email;

import com.becommerce.crm.communication.omnichannel.application.service.MessagingConsentPolicy;
import com.becommerce.crm.masterdata.company.mail.CompanyMailService;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Escreve (Eva), confere bloqueios e envia pela conta da empresa. Tenant já setado por quem chama. */
@Service
public class AiEmailService {

    public record Sample(String contactName, String subject, String body) {
    }

    private record Recipient(String email, LocalDateTime optOutAt, String phone, String companyName) {
    }

    private final AiEmailWriter writer;
    private final EmailContextReader contexts;
    private final EmailUnsubscribeTokens tokens;
    private final CompanyMailService mail;
    private final MessagingConsentPolicy consent;
    private final NamedParameterJdbcTemplate jdbc;

    public AiEmailService(AiEmailWriter writer, EmailContextReader contexts, EmailUnsubscribeTokens tokens,
                          CompanyMailService mail, MessagingConsentPolicy consent, NamedParameterJdbcTemplate jdbc) {
        this.writer = writer;
        this.contexts = contexts;
        this.tokens = tokens;
        this.mail = mail;
        this.consent = consent;
        this.jdbc = jdbc;
    }

    public Optional<String> blockedReason(UUID companyId, UUID contactId) {
        if (!mail.isConfigured(companyId)) {
            return Optional.of("Configure o e-mail da empresa.");
        }
        Optional<Recipient> r = recipient(companyId, contactId);
        if (r.isEmpty() || r.get().email() == null || r.get().email().isBlank()) {
            return Optional.of("Contato sem e-mail.");
        }
        if (r.get().optOutAt() != null) {
            return Optional.of("O contato pediu para não receber e-mails.");
        }
        return consent.blocked(companyId, contactId, r.get().phone());
    }

    public EmailDraft draft(UUID companyId, UUID agentProfileId, String objective, UUID contactId,
                            UUID opportunityId, String previousSubject) {
        EmailContext ctx = contexts.read(companyId, contactId, opportunityId).withPreviousSubject(previousSubject);
        return writer.write(companyId, agentProfileId, objective, ctx);
    }

    public Sample sample(UUID companyId, UUID agentProfileId, String objective, UUID contactId, UUID opportunityId) {
        EmailContext ctx = contactId == null ? contexts.sample(companyId)
                : contexts.read(companyId, contactId, opportunityId);
        EmailDraft d = writer.write(companyId, agentProfileId, objective, ctx);
        return new Sample(ctx.fullName(), d.subject(), d.body());
    }

    public void send(UUID companyId, UUID contactId, EmailDraft draft) {
        blockedReason(companyId, contactId).ifPresent(reason -> {
            throw new EmailBlockedException(reason);
        });
        Recipient r = recipient(companyId, contactId).orElseThrow();
        String link = tokens.link(companyId, contactId);
        mail.sendMarketing(companyId, r.email(), draft.subject(), html(draft.body(), r.companyName(), link), link);
    }

    static String html(String body, String companyName, String unsubscribeUrl) {
        String paragraphs = Arrays.stream(body.split("\\n\\s*\\n"))
                .map(p -> "<p>" + HtmlUtils.htmlEscape(p.strip()).replace("\n", "<br>") + "</p>")
                .collect(Collectors.joining("\n"));
        String sender = companyName == null ? "" : HtmlUtils.htmlEscape(companyName);
        return """
                <div style="font-family:Arial,sans-serif;font-size:15px;line-height:1.5;color:#1a1a1a">
                %s
                <hr style="border:none;border-top:1px solid #ddd;margin:24px 0 12px">
                <p style="font-size:12px;color:#777">%s · Não quer mais receber nossos e-mails?
                <a href="%s">Clique aqui</a>.</p>
                </div>""".formatted(paragraphs, sender, HtmlUtils.htmlEscape(unsubscribeUrl));
    }

    private Optional<Recipient> recipient(UUID companyId, UUID contactId) {
        List<Recipient> rows = jdbc.query("""
                SELECT c.email, c.email_opt_out_at, COALESCE(NULLIF(c.mobile, ''), NULLIF(c.phone, '')) AS phone,
                       (SELECT COALESCE(NULLIF(trading_name, ''), legal_name) FROM companies WHERE id = :c) AS company
                  FROM contacts c WHERE c.company_id = :c AND c.id = :id AND c.deleted_at IS NULL""",
                Map.of("c", companyId, "id", contactId),
                (rs, n) -> new Recipient(rs.getString("email"),
                        rs.getTimestamp("email_opt_out_at") == null ? null
                                : rs.getTimestamp("email_opt_out_at").toLocalDateTime(),
                        rs.getString("phone"), rs.getString("company")));
        return rows.stream().findFirst();
    }
}
```

`EmailBlockedException.java` (mesmo pacote, igual a `EmailDraftException`, com construtor `(String reason)`).

Conferir o pacote de `MessagingConsentPolicy` com `grep -rl "class MessagingConsentPolicy" backend/src/main/java` e ajustar o import.

- [ ] **Step 4: Rodar e ver passar**

Run: `cd backend && mvn -q -o test -Dtest=AiEmailServiceTest` → PASS. Rodar também `-Dtest=CompanyMailServiceTest` se existir (a sobrecarga nova não pode quebrar os envios atuais).

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/becommerce/crm/masterdata/company/mail backend/src/main/java/com/becommerce/crm/automation/ai/application/email backend/src/test/java/com/becommerce/crm/automation/ai/application/email/AiEmailServiceTest.java
git commit -m "feat(email): envio pela conta da empresa com descadastro e bloqueios"
```

---

### Task 5: Campanha por e-mail (backend)

**Files:**
- Modify: `backend/src/main/java/com/becommerce/crm/automation/campaign/domain/CampaignChannel.java` (campos `agentProfileId`, `objective`, `previewedAt`; `createEmail(...)`)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/campaign/application/dto/AttachChannelRequest.java` (templateId opcional, `agentProfileId`, `objective`)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/campaign/application/service/CampaignService.java:153-195` (`attachChannel`), `schedule`/`executeNow` (trava), novo `emailPreview`
- Modify: `backend/src/main/java/com/becommerce/crm/automation/campaign/infrastructure/persistence/CampaignEventRepositoryImpl.java` (`saveChannel`, `mapChannel`, `markPreviewed`, `email_subject`)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/campaign/application/port/output/AudienceResolver.java` + `infrastructure/audience/AudienceResolverImpl.java` (filtro por e-mail)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/campaign/application/service/CampaignExecutionService.java:109-131,210-250` (canal EMAIL sem template; `sendOne` por canal)
- Create: `backend/src/main/java/com/becommerce/crm/automation/campaign/infrastructure/dispatcher/EmailCampaignDispatcher.java`
- Modify: `backend/src/main/java/com/becommerce/crm/automation/campaign/application/port/output/CampaignChannelDispatcher.java` (`SendCommand` com `recipientId`)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/campaign/web/CampaignController.java` (`POST /{id}/email-preview`)
- Test: `CampaignServiceTest`, `CampaignExecutionServiceTest`, `AudienceResolverImplTest` (se existir; senão no `CampaignExecutionServiceTest`), `EmailCampaignDispatcherTest`

**Interfaces:**
- Consumes: Task 4 `AiEmailService.draft/send/sample/blockedReason`, `EmailDraft`.
- Produces:
  - `CampaignChannel.createEmail(UUID companyId, UUID campaignId, UUID providerChannelId, UUID agentProfileId, String objective)`; getters `getAgentProfileId()`, `getObjective()`, `getPreviewedAt()`; `isEmail()`.
  - `AttachChannelRequest(String channelType, UUID providerChannelId, UUID templateId, UUID agentProfileId, String objective)`.
  - `CampaignChannelDispatcher.SendCommand(UUID companyId, UUID providerChannelId, String to, String body, UUID recipientId)` (o construtor antigo de 4 campos continua, delegando com `recipientId = null`).
  - `AudienceResolver.resolve(UUID companyId, AudienceType type, String criteriaJson, boolean byEmail)` (o de 3 parâmetros delega com `false`).
  - `CampaignService.emailPreview(UUID companyId, UUID campaignId): List<AiEmailService.Sample>` (até 3) e `POST /api/v1/companies/{companyId}/campaigns/{campaignId}/email-preview` (ver o prefixo exato em `CampaignController`).

- [ ] **Step 1: Testes que falham**

`CampaignServiceTest`:

```java
@Test
void emailChannelNeedsAgentAndObjectiveNotTemplate() {
    // omnichannel channel do tipo EMAIL e ACTIVE; request sem templateId, com agentProfileId e objective
    CampaignResponse r = service.attachChannel(companyId, campaignId,
            new AttachChannelRequest("EMAIL", emailChannelId, null, agentId, "Kit fim de ano"), actor);
    verify(eventRepository).saveChannel(argThat(c -> c.isEmail() && agentId.equals(c.getAgentProfileId())
            && "Kit fim de ano".equals(c.getObjective()) && c.getTemplateId() == null));
}

@Test
void emailChannelWithoutObjectiveIsRejected() {
    assertThatThrownBy(() -> service.attachChannel(companyId, campaignId,
            new AttachChannelRequest("EMAIL", emailChannelId, null, agentId, " "), actor))
            .isInstanceOf(CampaignValidationException.class).hasMessageContaining("objetivo");
}

@Test
void emailCampaignCannotBeScheduledBeforeThePreview() {
    // canal EMAIL com previewedAt null → schedule lança CampaignValidationException("Veja as amostras...")
}

@Test
void previewMarksTheChannelAndReturnsUpToThreeSamples() {
    // audienceResolver.resolve(..., true) devolve 5 destinatários; aiEmail.sample(...) devolve Sample
    List<AiEmailService.Sample> samples = service.emailPreview(companyId, campaignId);
    assertThat(samples).hasSize(3);
    verify(eventRepository).markPreviewed(campaignId);
}
```

`CampaignExecutionServiceTest`:

```java
@Test
void emailCampaignRunsWithoutTemplateAndUsesTheEmailDispatcher() {
    // canal EMAIL (templateId null); execute() não chama templateRepository e cria snapshot "email:<objetivo>"
    // sendOne usa o dispatcher que supports("EMAIL") com SendCommand.recipientId = id do contato
}

@Test
void whatsappCampaignStillUsesTheWhatsAppDispatcher() {
    // regressão: canal WHATSAPP continua escolhendo o dispatcher WHATSAPP
}
```

`EmailCampaignDispatcherTest`:

```java
@Test
void writesAndSendsForTheRecipient() {
    when(aiEmail.draft(companyId, agentId, "Kit", contactId, null, null)).thenReturn(new EmailDraft("A", "B"));
    var result = dispatcher.send(new CampaignChannelDispatcher.SendCommand(companyId, channelId, null, null, contactId),
            agentId, "Kit");
    verify(aiEmail).send(companyId, contactId, new EmailDraft("A", "B"));
    assertThat(result.subject()).isEqualTo("A");
}

@Test
void blockedRecipientBecomesDispatchException() {
    when(aiEmail.blockedReason(companyId, contactId)).thenReturn(Optional.of("O contato pediu para não receber e-mails."));
    assertThatThrownBy(() -> dispatcher.send(cmd, agentId, "Kit"))
            .isInstanceOf(CampaignChannelDispatcher.DispatchException.class)
            .hasMessageContaining("não receber");
}
```

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd backend && mvn -q -o test -Dtest='CampaignServiceTest,CampaignExecutionServiceTest,EmailCampaignDispatcherTest'` → FAIL.

- [ ] **Step 3: Implementar o domínio e a persistência**

`CampaignChannel`: acrescentar os três campos ao construtor privado e a `reconstitute` (novo `reconstitute` com 11 parâmetros; o antigo de 8 delega com nulos), e:

```java
public static CampaignChannel createEmail(UUID companyId, UUID campaignId, UUID providerChannelId,
                                          UUID agentProfileId, String objective) {
    if (providerChannelId == null) {
        throw new IllegalArgumentException("Canal do provider é obrigatório.");
    }
    if (agentProfileId == null) {
        throw new IllegalArgumentException("Escolha o agente que escreve os e-mails.");
    }
    if (objective == null || objective.isBlank()) {
        throw new IllegalArgumentException("Escreva o objetivo do e-mail.");
    }
    return new CampaignChannel(UUID.randomUUID(), companyId, campaignId, "EMAIL", providerChannelId, null, 0,
            LocalDateTime.now(), agentProfileId, objective.strip(), null);
}

public boolean isEmail() { return "EMAIL".equalsIgnoreCase(channelType); }
```

`CampaignEventRepositoryImpl.saveChannel`: incluir `agent_profile_id`, `objective` nas colunas, valores e no `ON CONFLICT DO UPDATE` (e `previewed_at = NULL` quando agente/objetivo mudarem: `previewed_at = CASE WHEN campaign_channels.agent_profile_id IS DISTINCT FROM EXCLUDED.agent_profile_id OR campaign_channels.objective IS DISTINCT FROM EXCLUDED.objective THEN NULL ELSE campaign_channels.previewed_at END`). `mapChannel` lê as três colunas novas. Novo:

```java
@Override
public void markPreviewed(UUID campaignId) {
    jdbc.update("UPDATE campaign_channels SET previewed_at = CURRENT_TIMESTAMP WHERE campaign_id = :id",
            Map.of("id", campaignId));
}

@Override
public void saveEmailSubject(UUID eventId, String subject) {
    jdbc.update("UPDATE campaign_message_events SET email_subject = :s WHERE id = :id",
            Map.of("id", eventId, "s", subject));
}
```

(declarar os dois em `CampaignEventRepository`).

`AudienceResolverImpl.resolve(..., boolean byEmail)`: com `byEmail`, o filtro vira

```java
String filter = byEmail
        ? "AND NULLIF(c.email, '') IS NOT NULL AND c.email_opt_out_at IS NULL"
        : phoneFilter;
```

e os três `SELECT` usam `%s` com `filter` (o `phone` continua no `SELECT`; o e-mail é lido no envio). O `resolve` de 3 parâmetros chama `resolve(..., false)`.

- [ ] **Step 4: Implementar serviço, execução e disparador**

`CampaignService.attachChannel`: depois de validar o canal omnichannel,

```java
boolean email = "EMAIL".equalsIgnoreCase(request.channelType())
        || omniChannel.getType() == com.becommerce.crm.communication.omnichannel.domain.ChannelType.EMAIL;
if (email) {
    if (request.agentProfileId() == null) {
        throw new CampaignValidationException("Escolha o agente que escreve os e-mails.");
    }
    if (request.objective() == null || request.objective().isBlank()) {
        throw new CampaignValidationException("Escreva o objetivo do e-mail.");
    }
    eventRepository.saveChannel(CampaignChannel.createEmail(companyId, campaignId, request.providerChannelId(),
            request.agentProfileId(), request.objective()));
    CampaignAudit.record(auditor, companyId, AuditAction.UPDATE, campaignId,
            "Canal de e-mail vinculado à campanha", actorUserId,
            Map.of("channelType", "EMAIL", "agentProfileId", request.agentProfileId().toString()));
    return withChannel(campaign);
}
if (request.templateId() == null) {
    throw new CampaignValidationException("Escolha o modelo da mensagem.");
}
// ... fluxo de template atual, sem mudança
```

Em `schedule` e `executeNow`, antes de mudar o status:

```java
eventRepository.findChannelByCampaignId(campaignId).filter(CampaignChannel::isEmail).ifPresent(ch -> {
    if (companyMailService == null || !companyMailService.isConfigured(companyId)) {
        throw new CampaignValidationException("Configure o e-mail da empresa.");
    }
    if (ch.getPreviewedAt() == null) {
        throw new CampaignValidationException("Veja as amostras dos e-mails antes de agendar ou disparar.");
    }
});
```

Injetar `AiEmailService` e `CompanyMailService` por setter opcional (`@Autowired(required = false)`), como os outros serviços opcionais do projeto.

`emailPreview`:

```java
@Transactional
public List<AiEmailService.Sample> emailPreview(UUID companyId, UUID campaignId) {
    try {
        TenantContext.setCompanyId(companyId);
        Campaign campaign = requireOwned(companyId, campaignId);
        CampaignChannel ch = eventRepository.findChannelByCampaignId(campaignId).filter(CampaignChannel::isEmail)
                .orElseThrow(() -> new CampaignValidationException("A campanha não usa o canal de e-mail."));
        List<AudienceResolver.Recipient> recipients = audienceResolver.resolve(
                companyId, campaign.getAudienceType(), campaign.getAudienceCriteria(), true);
        List<AiEmailService.Sample> samples = recipients.isEmpty()
                ? List.of(aiEmailService.sample(companyId, ch.getAgentProfileId(), ch.getObjective(), null, null))
                : recipients.stream().limit(3).map(r -> aiEmailService.sample(companyId,
                        ch.getAgentProfileId(), ch.getObjective(), r.id(), null)).toList();
        eventRepository.markPreviewed(campaignId);
        return samples;
    } finally {
        TenantContext.clear();
    }
}
```

(declarar em `CampaignUseCase` e expor no controller: `@PostMapping(".../campaigns/{campaignId}/email-preview")` com a mesma autorização do `executeNow`.)

`CampaignChannelDispatcher.SendCommand`:

```java
record SendCommand(UUID companyId, UUID providerChannelId, String to, String body, UUID recipientId) {
    public SendCommand(UUID companyId, UUID providerChannelId, String to, String body) {
        this(companyId, providerChannelId, to, body, null);
    }
}
```

`EmailCampaignDispatcher`:

```java
package com.becommerce.crm.automation.campaign.infrastructure.dispatcher;

import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.ai.application.email.EmailBlockedException;
import com.becommerce.crm.automation.ai.application.email.EmailDraft;
import com.becommerce.crm.automation.ai.application.email.EmailDraftException;
import com.becommerce.crm.automation.campaign.application.port.output.CampaignChannelDispatcher;
import com.becommerce.crm.masterdata.company.mail.MailNotConfiguredException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Campanha por e-mail: a Eva escreve para o destinatário e o e-mail sai pela conta da empresa. */
@Component
public class EmailCampaignDispatcher implements CampaignChannelDispatcher {

    public record EmailResult(String subject) {
    }

    private final AiEmailService aiEmail;

    public EmailCampaignDispatcher(AiEmailService aiEmail) {
        this.aiEmail = aiEmail;
    }

    @Override
    public boolean supports(String channelType) {
        return "EMAIL".equalsIgnoreCase(channelType);
    }

    /** Sem agente/objetivo não dá para escrever: a execução chama a sobrecarga abaixo. */
    @Override
    public SendResult send(SendCommand command) {
        throw new DispatchException("Campanha de e-mail sem agente e objetivo.");
    }

    public EmailResult send(SendCommand command, UUID agentProfileId, String objective) {
        if (command.recipientId() == null) {
            throw new DispatchException("Destinatário inválido.");
        }
        aiEmail.blockedReason(command.companyId(), command.recipientId()).ifPresent(reason -> {
            throw new DispatchException(reason);
        });
        try {
            EmailDraft draft = aiEmail.draft(command.companyId(), agentProfileId, objective,
                    command.recipientId(), null, null);
            aiEmail.send(command.companyId(), command.recipientId(), draft);
            return new EmailResult(draft.subject());
        } catch (EmailDraftException | EmailBlockedException | MailNotConfiguredException e) {
            throw new DispatchException(e.getMessage());
        } catch (RuntimeException e) {
            throw new DispatchException("Falha ao enviar o e-mail: " + e.getMessage());
        }
    }
}
```

`CampaignExecutionService`:
- No `execute` (linhas ~109-131): `MessageTemplate template` só quando `!channel.isEmail()`; snapshot `channel.isEmail() ? "email:" + channel.getObjective() : "v" + ...`; público com `audienceResolver.resolve(companyId, type, criteria, channel.isEmail())`.
- O loop do lote passa o `channel` para `sendOne(companyId, channel, event)`.
- `sendOne`:

```java
private void sendOne(UUID companyId, CampaignChannel channel, CampaignMessageEvent event) {
    event.recordAttempt();
    try {
        if (channel.isEmail()) {
            EmailCampaignDispatcher email = dispatchers.stream()
                    .filter(d -> d instanceof EmailCampaignDispatcher).map(EmailCampaignDispatcher.class::cast)
                    .findFirst().orElseThrow(() -> new CampaignChannelDispatcher.DispatchException(
                            "Disparador de e-mail não configurado."));
            EmailCampaignDispatcher.EmailResult r = email.send(new CampaignChannelDispatcher.SendCommand(
                    companyId, channel.getProviderChannelId(), null, null, event.getRecipientId()),
                    channel.getAgentProfileId(), channel.getObjective());
            event.markSent(null);
            eventRepository.saveEmailSubject(event.getId(), r.subject());
        } else {
            if (event.getRecipientPhone() == null || event.getRecipientPhone().isBlank()) {
                event.markFailed("Destinatário sem telefone válido");
                persist(event);
                return;
            }
            CampaignChannelDispatcher dispatcher = dispatchers.stream()
                    .filter(d -> d.supports(channel.getChannelType())).findFirst()
                    .orElseThrow(() -> new CampaignChannelDispatcher.DispatchException(
                            "Dispatcher " + channel.getChannelType() + " não configurado."));
            CampaignChannelDispatcher.SendResult result = dispatcher.send(new CampaignChannelDispatcher.SendCommand(
                    companyId, channel.getProviderChannelId(), event.getRecipientPhone(), renderBodyFor(event),
                    event.getRecipientId()));
            event.markSent(result.externalMessageId());
        }
    } catch (Exception e) {
        if (event.canRetry()) {
            event.backToPending(e.getMessage());
        } else {
            event.markFailed(e.getMessage());
        }
    }
    persist(event);
}
```

(o `saveEmailSubject` roda depois de `persist(event)` se o insert do evento ainda não tiver acontecido; os eventos já existem — criados em `insertAllIgnoringConflicts` — então a ordem está ok.)

- [ ] **Step 5: Rodar e ver passar**

Run: `cd backend && mvn -q -o test -Dtest='CampaignServiceTest,CampaignExecutionServiceTest,EmailCampaignDispatcherTest,WhatsAppCampaignDispatcherTest'` → PASS (o último é regressão; se não existir, ignorar).

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/becommerce/crm/automation/campaign backend/src/test/java/com/becommerce/crm/automation/campaign
git commit -m "feat(campanhas): canal E-mail com a Eva escrevendo por pessoa e amostras"
```

---

### Task 6: Campanha por e-mail (front)

**Files:**
- Modify: `frontend-refine/src/features/automation/campaigns/types/campaign.types.ts` (campos do canal)
- Modify: `frontend-refine/src/features/automation/campaigns/services/campaign.service.ts` (`attachChannel` com agente/objetivo; `emailPreview`)
- Modify: `frontend-refine/src/features/automation/campaigns/hooks/useCampaigns.ts` (`useCampaignEmailPreview`)
- Modify: `frontend-refine/src/features/automation/campaigns/components/CampaignWizard.tsx` (passos Canal e Mensagem)
- Create: `frontend-refine/src/features/automation/campaigns/components/EmailSamples.tsx`
- Test: `frontend-refine/src/__tests__/features/automation/campaigns/campaign-email.test.tsx`

**Interfaces:**
- Consumes: Task 5 — `POST .../campaigns/{id}/channel` com `{channelType:"EMAIL", providerChannelId, agentProfileId, objective}`; `POST .../campaigns/{id}/email-preview` → `Array<{contactName, subject, body}>`; resposta da campanha com `channelType`, `agentProfileId`, `objective`, `previewedAt` (acrescentar esses campos em `CampaignResponse` no backend, junto da Task 5, se `withChannel` ainda não expõe — conferir `CampaignResponse.java`).
- Produces: `EmailSamples({ samples }: { samples: EmailSample[] })`; `type EmailSample = { contactName: string; subject: string; body: string }`.

- [ ] **Step 1: Teste que falha**

```tsx
import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { EmailSamples } from "@/features/automation/campaigns/components/EmailSamples";

describe("EmailSamples", () => {
  it("mostra assunto, pessoa e corpo de cada amostra", () => {
    render(
      <EmailSamples
        samples={[
          { contactName: "Raquel Alves", subject: "Seu kit de fim de ano", body: "Oi Raquel,\n\nTudo bem?" },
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
```

E no mesmo arquivo, um teste do wizard: com canal E-mail escolhido, o passo Mensagem mostra "Agente que escreve" e "Objetivo", e o botão de avançar para Agendamento fica desabilitado até "Ver 3 amostras" devolver amostras (mockar `useCampaignEmailPreview` e os hooks que o wizard já usa — copiar os mocks de um teste existente do wizard: `grep -rln "CampaignWizard" frontend-refine/src/__tests__`).

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd frontend-refine && npx vitest run src/__tests__/features/automation/campaigns/campaign-email.test.tsx` → FAIL.

- [ ] **Step 3: Implementar**

`EmailSamples.tsx`:

```tsx
"use client";

import { Mail } from "lucide-react";

export type EmailSample = { contactName: string; subject: string; body: string };

/** Amostras escritas pela Eva antes de disparar: assunto, para quem e o texto. */
export function EmailSamples({ samples }: { samples: EmailSample[] }) {
  return (
    <ul className="space-y-3">
      {samples.map((s, i) => (
        <li key={i} className="rounded-lg border p-3">
          <p className="flex items-center gap-2 text-xs text-muted-foreground">
            <Mail className="h-3.5 w-3.5" /> Para {s.contactName}
          </p>
          <p className="mt-1 font-medium">{s.subject}</p>
          <p className="mt-2 whitespace-pre-line text-sm">{s.body}</p>
        </li>
      ))}
    </ul>
  );
}
```

`campaign.service.ts`: `attachChannel(campaignId, { channelType, providerChannelId, templateId?, agentProfileId?, objective? })` (só repassa o corpo) e

```ts
async emailPreview(campaignId: string): Promise<EmailSample[]> {
  return (await api.post<EmailSample[]>(`${BASE}/${campaignId}/email-preview`)).data;
},
```

(`BASE` é o mesmo prefixo que `attachChannel` usa no arquivo.)

`useCampaigns.ts`:

```ts
export function useCampaignEmailPreview() {
  return useMutation({
    mutationFn: (campaignId: string) => CampaignService.emailPreview(campaignId),
    onError: (error: Error) => toast.error(error.message || "Não foi possível gerar as amostras."),
  });
}
```

`CampaignWizard.tsx`:
- Estado ganha `channelType: "WHATSAPP" | "EMAIL"`, `agentProfileId: string`, `objective: string`, `samples: EmailSample[]` (inicial `"WHATSAPP"`, `""`, `""`, `[]`; carregar de `campaign` quando editar).
- Passo "Canal" (linha ~350): um seletor com WhatsApp e E-mail; com E-mail, o select de canais lista os canais `type === "EMAIL"` ativos; se não houver, aviso "Configure o e-mail da empresa em Configurações → E-mail".
- Passo "Mensagem": com E-mail, no lugar do modelo, select "Agente que escreve" (lista de `useAgentsOverview()` filtrada por `category === "EMAIL"` primeiro, depois os demais) e `Textarea` "Objetivo" (placeholder `"Ex.: convidar para o kit de fim de ano com 10% até 15/12"`), botão **Ver 3 amostras** que salva o canal (`attachChannel` com `channelType: "EMAIL"`) e chama `useCampaignEmailPreview`, mostrando `<EmailSamples>`.
- Validação do passo Mensagem (switch da linha ~138): com E-mail, exige agente, objetivo e `samples.length > 0`.
- O salvamento final (linha ~202-220) não cria template quando `channelType === "EMAIL"`.

- [ ] **Step 4: Rodar e ver passar**

Run: `cd frontend-refine && npx vitest run src/__tests__/features/automation/campaigns` → PASS; `npx tsc --noEmit -p .`; prettier nos arquivos tocados.

- [ ] **Step 5: Commit**

```bash
git add frontend-refine/src/features/automation/campaigns frontend-refine/src/__tests__/features/automation/campaigns
git commit -m "feat(campanhas): canal E-mail no assistente com agente, objetivo e amostras"
```

---

### Task 7: Follow-up por e-mail no Workflow (backend)

**Files:**
- Modify: `backend/src/main/java/com/becommerce/crm/automation/workflow/domain/ActionType.java` (`SEND_AI_EMAIL`)
- Create: `backend/src/main/java/com/becommerce/crm/automation/workflow/application/port/output/AiEmailFollowUpRepository.java`
- Create: `backend/src/main/java/com/becommerce/crm/automation/workflow/infrastructure/persistence/AiEmailFollowUpJdbcRepository.java`
- Create: `backend/src/main/java/com/becommerce/crm/automation/workflow/application/service/AiEmailFollowUpService.java`
- Create: `backend/src/main/java/com/becommerce/crm/automation/workflow/infrastructure/scheduler/AiEmailFollowUpScanner.java`
- Modify: `backend/src/main/java/com/becommerce/crm/automation/workflow/application/service/WorkflowActionRunner.java:156-160` (case novo)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/workflow/application/service/WorkflowService.java` (validação da ação, trava no `activate`, `emailPreview`)
- Modify: `backend/src/main/java/com/becommerce/crm/automation/workflow/web/WorkflowController.java` (`POST .../workflows/email-preview`)
- Test: `AiEmailFollowUpServiceTest`, `WorkflowServiceTest` (casos novos), `WorkflowActionRunnerTest` (case novo)

**Interfaces:**
- Consumes: Task 4 `AiEmailService.blockedReason/draft/send/sample`; `ActivityUseCase.create(companyId, CreateActivityRequest, actor)` (já usado no runner).
- Produces:
  - `record FollowUp(UUID id, UUID companyId, UUID workflowId, UUID opportunityId, UUID stageId, UUID contactId, UUID agentProfileId, String objective, int sends, int maxSends, int everyHours, LocalDateTime nextAt, String lastSubject, int failures, String status, String stopReason)` em `AiEmailFollowUpRepository`
  - `AiEmailFollowUpRepository`: `Optional<FollowUp> start(FollowUp)` (INSERT ... ON CONFLICT DO NOTHING RETURNING), `List<FollowUp> due(UUID companyId, int limit)`, `void save(FollowUp)`, `List<UUID> dueCompanies()` (chama a função SQL da Task 1), `Optional<OpportunityState> opportunity(UUID companyId, UUID opportunityId)` com `record OpportunityState(UUID stageId, String status, UUID contactId)`
  - `AiEmailFollowUpService.start(Workflow workflow, String configJson, WorkflowTriggerEvent event): String` e `AiEmailFollowUpService.process(FollowUp f): FollowUp` (estado novo, já salvo)
  - Motivos de parada (constantes): `ETAPA_MUDOU`, `NEGOCIO_FECHADO`, `CONTATO_BLOQUEADO`, `SEM_EMAIL_EMPRESA`, `WORKFLOW_INATIVO`, `AGENTE_EXCLUIDO`, `FALHA_IA`
  - `WorkflowService.emailPreview(UUID companyId, EmailPreviewRequest r): AiEmailService.Sample` com `record EmailPreviewRequest(UUID agentProfileId, String objective, String stageName)`

- [ ] **Step 1: Testes que falham**

`AiEmailFollowUpServiceTest` (mocks: repositório, `AiEmailService`, `ActivityUseCase`, `WorkflowRepository`):

```java
@Test
void startCreatesTheFollowUpAndSendsTheFirstEmailNow() {
    when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
    when(repo.start(any())).thenAnswer(inv -> Optional.of(inv.getArgument(0)));
    when(aiEmail.blockedReason(companyId, contactId)).thenReturn(Optional.empty());
    when(aiEmail.draft(companyId, agentId, "Retomar", contactId, oppId, null)).thenReturn(new EmailDraft("A1", "B1"));

    service.start(workflow, "{\"agentProfileId\":\"" + agentId + "\",\"objective\":\"Retomar\",\"maxSends\":2,\"everyHours\":72}", event);

    verify(aiEmail).send(companyId, contactId, new EmailDraft("A1", "B1"));
    verify(repo).save(argThat(f -> f.sends() == 1 && "ATIVO".equals(f.status())
            && f.nextAt().isAfter(LocalDateTime.now().plusHours(71)) && "A1".equals(f.lastSubject())));
    verify(activities).create(eq(companyId), argThat(r -> r.type() == ActivityType.EMAIL && "A1".equals(r.subject())), any());
}

@Test
void secondSendTellsTheAiThePreviousSubjectAndFinishes() {
    FollowUp f = followUp(1, 2, "A1");
    when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
    when(aiEmail.draft(companyId, agentId, "Retomar", contactId, oppId, "A1")).thenReturn(new EmailDraft("A2", "B2"));

    FollowUp after = service.process(f);

    assertThat(after.sends()).isEqualTo(2);
    assertThat(after.status()).isEqualTo("CONCLUIDO");
}

@Test
void stopsWhenTheStageChanged() {
    when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(UUID.randomUUID(), "OPEN", contactId)));
    FollowUp after = service.process(followUp(1, 2, "A1"));
    assertThat(after.status()).isEqualTo("PARADO");
    assertThat(after.stopReason()).isEqualTo("ETAPA_MUDOU");
    verify(aiEmail, never()).send(any(), any(), any());
}

@Test
void stopsWhenTheDealIsClosedOrGone() {
    when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "WON", contactId)));
    assertThat(service.process(followUp(1, 2, "A1")).stopReason()).isEqualTo("NEGOCIO_FECHADO");
    when(repo.opportunity(companyId, oppId)).thenReturn(Optional.empty());
    assertThat(service.process(followUp(1, 2, "A1")).stopReason()).isEqualTo("NEGOCIO_FECHADO");
}

@Test
void stopsWhenTheContactIsBlockedOrTheCompanyHasNoMail() {
    when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
    when(aiEmail.blockedReason(companyId, contactId)).thenReturn(Optional.of("O contato pediu para não receber e-mails."));
    assertThat(service.process(followUp(1, 2, "A1")).stopReason()).isEqualTo("CONTATO_BLOQUEADO");
    when(aiEmail.blockedReason(companyId, contactId)).thenReturn(Optional.of("Configure o e-mail da empresa."));
    assertThat(service.process(followUp(1, 2, "A1")).stopReason()).isEqualTo("SEM_EMAIL_EMPRESA");
}

@Test
void aiFailureRetriesInOneHourAndStopsAfterThree() {
    when(repo.opportunity(companyId, oppId)).thenReturn(Optional.of(new OpportunityState(stageId, "OPEN", contactId)));
    when(aiEmail.draft(any(), any(), any(), any(), any(), any())).thenThrow(new EmailDraftException("x"));
    FollowUp once = service.process(followUp(1, 2, "A1"));
    assertThat(once.failures()).isEqualTo(1);
    assertThat(once.nextAt()).isBefore(LocalDateTime.now().plusMinutes(61));
    FollowUp third = service.process(withFailures(followUp(1, 2, "A1"), 2));
    assertThat(third.stopReason()).isEqualTo("FALHA_IA");
}
```

`WorkflowServiceTest`:

```java
@Test
void aiEmailActionNeedsAgentAndObjectiveAndABusinessTrigger() {
    // create com SEND_AI_EMAIL sem objective → WorkflowValidationException("Escreva o objetivo do e-mail.")
    // create com trigger CONTACT_CREATED + SEND_AI_EMAIL → WorkflowValidationException("...gatilho de negócio...")
}

@Test
void cannotActivateBeforeThePreview() {
    // workflow com ação SEND_AI_EMAIL e config sem "previewedAt" → activate lança WorkflowValidationException("Gere uma amostra do e-mail antes de ativar.")
    // com "previewedAt" → ativa
}
```

`WorkflowActionRunnerTest`: `SEND_AI_EMAIL` delega para `AiEmailFollowUpService.start(...)` e devolve a mensagem dele.

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd backend && mvn -q -o test -Dtest='AiEmailFollowUpServiceTest,WorkflowServiceTest,WorkflowActionRunnerTest'` → FAIL.

- [ ] **Step 3: Repositório**

```java
package com.becommerce.crm.automation.workflow.application.port.output;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Follow-ups de e-mail (V221): um por workflow + negócio + etapa. */
public interface AiEmailFollowUpRepository {

    record FollowUp(UUID id, UUID companyId, UUID workflowId, UUID opportunityId, UUID stageId, UUID contactId,
                    UUID agentProfileId, String objective, int sends, int maxSends, int everyHours,
                    LocalDateTime nextAt, String lastSubject, int failures, String status, String stopReason) {

        public FollowUp sent(String subject, LocalDateTime now) {
            int n = sends + 1;
            boolean done = n >= maxSends;
            return new FollowUp(id, companyId, workflowId, opportunityId, stageId, contactId, agentProfileId,
                    objective, n, maxSends, everyHours, done ? nextAt : now.plusHours(everyHours), subject, 0,
                    done ? "CONCLUIDO" : "ATIVO", null);
        }

        public FollowUp stopped(String reason) {
            return new FollowUp(id, companyId, workflowId, opportunityId, stageId, contactId, agentProfileId,
                    objective, sends, maxSends, everyHours, nextAt, lastSubject, failures, "PARADO", reason);
        }

        public FollowUp failed(LocalDateTime now) {
            return new FollowUp(id, companyId, workflowId, opportunityId, stageId, contactId, agentProfileId,
                    objective, sends, maxSends, everyHours, now.plusHours(1), lastSubject, failures + 1, status, null);
        }
    }

    record OpportunityState(UUID stageId, String status, UUID contactId) {
    }

    Optional<FollowUp> start(FollowUp followUp);

    List<FollowUp> due(UUID companyId, int limit);

    void save(FollowUp followUp);

    List<UUID> dueCompanies();

    Optional<OpportunityState> opportunity(UUID companyId, UUID opportunityId);

    boolean workflowActive(UUID companyId, UUID workflowId);
}
```

`AiEmailFollowUpJdbcRepository` (NamedParameterJdbcTemplate):

```java
@Override
public Optional<FollowUp> start(FollowUp f) {
    List<FollowUp> rows = jdbc.query("""
            INSERT INTO ai_email_followups (id, company_id, workflow_id, opportunity_id, stage_id, contact_id,
                agent_profile_id, objective, max_sends, every_hours, next_at)
            VALUES (:id, :c, :w, :o, :s, :ct, :a, :obj, :max, :every, :next)
            ON CONFLICT (workflow_id, opportunity_id, stage_id) DO NOTHING
            RETURNING *""", params(f), this::map);
    return rows.stream().findFirst();
}

@Override
public List<FollowUp> due(UUID companyId, int limit) {
    return jdbc.query("""
            SELECT * FROM ai_email_followups
             WHERE company_id = :c AND status = 'ATIVO' AND next_at <= CURRENT_TIMESTAMP
             ORDER BY next_at LIMIT :limit""", Map.of("c", companyId, "limit", limit), this::map);
}

@Override
public void save(FollowUp f) {
    jdbc.update("""
            UPDATE ai_email_followups SET sends = :sends, next_at = :next, last_subject = :subject,
                   failures = :failures, status = :status, stop_reason = :reason, updated_at = CURRENT_TIMESTAMP
             WHERE id = :id AND company_id = :c""", params(f));
}

@Override
public List<UUID> dueCompanies() {
    return jdbc.queryForList("SELECT app.ai_email_followup_due_companies()", Map.of(), UUID.class);
}

@Override
public Optional<OpportunityState> opportunity(UUID companyId, UUID opportunityId) {
    return jdbc.query("""
            SELECT stage_id, status, contact_id FROM opportunities WHERE company_id = :c AND id = :id""",
            Map.of("c", companyId, "id", opportunityId),
            (rs, n) -> new OpportunityState(rs.getObject("stage_id", UUID.class), rs.getString("status"),
                    rs.getObject("contact_id", UUID.class))).stream().findFirst();
}

@Override
public boolean workflowActive(UUID companyId, UUID workflowId) {
    Boolean active = jdbc.query("SELECT active FROM workflows WHERE company_id = :c AND id = :id",
            Map.of("c", companyId, "id", workflowId), (rs, n) -> rs.getBoolean(1)).stream().findFirst().orElse(false);
    return Boolean.TRUE.equals(active);
}
```

(`params(f)` monta o `MapSqlParameterSource` com todos os campos; `map` lê todas as colunas. Conferir o nome da coluna de ativo em `workflows` — `grep -n "CREATE TABLE workflows" -A20 backend/src/main/resources/db/migration/*.sql` — e o status de negócio ganho/perdido em `opportunities.status` — `OPEN`, `WON`, `LOST`.)

- [ ] **Step 4: Serviço, runner e scanner**

```java
package com.becommerce.crm.automation.workflow.application.service;

// imports: AiEmailService, EmailDraft, EmailDraftException, EmailBlockedException, MailNotConfiguredException,
// AiEmailFollowUpRepository (+ FollowUp, OpportunityState), ActivityUseCase, CreateActivityRequest, ActivityType,
// Workflow, WorkflowTriggerEvent, ObjectMapper, JsonNode, LocalDateTime, UUID, Optional

/** Follow-up por e-mail: primeiro envio na hora; os seguintes pelo scanner, até o limite ou uma parada. */
@Service
public class AiEmailFollowUpService {

    static final String STAGE_CHANGED = "ETAPA_MUDOU";
    static final String DEAL_CLOSED = "NEGOCIO_FECHADO";
    static final String CONTACT_BLOCKED = "CONTATO_BLOQUEADO";
    static final String NO_COMPANY_MAIL = "SEM_EMAIL_EMPRESA";
    static final String WORKFLOW_OFF = "WORKFLOW_INATIVO";
    static final String AGENT_GONE = "AGENTE_EXCLUIDO";
    static final String AI_FAILED = "FALHA_IA";
    static final int MAX_FAILURES = 3;
    private static final String NO_MAIL_REASON = "Configure o e-mail da empresa.";
    private static final UUID SYSTEM_ACTOR = new UUID(0L, 0L);

    private final AiEmailFollowUpRepository repo;
    private final AiEmailService aiEmail;
    private final ActivityUseCase activities;
    private final ObjectMapper mapper;

    public AiEmailFollowUpService(AiEmailFollowUpRepository repo, AiEmailService aiEmail,
                                  ActivityUseCase activities, ObjectMapper mapper) {
        this.repo = repo;
        this.aiEmail = aiEmail;
        this.activities = activities;
        this.mapper = mapper;
    }

    public String start(Workflow workflow, String configJson, WorkflowTriggerEvent event) {
        if (event.opportunityId() == null) {
            return "Não enviado: o gatilho não tem negócio.";
        }
        JsonNode cfg = read(configJson);
        UUID agent = uuid(cfg, "agentProfileId");
        String objective = cfg.path("objective").asText("").strip();
        if (agent == null || objective.isEmpty()) {
            return "Não enviado: ação sem agente ou objetivo.";
        }
        Optional<OpportunityState> opp = repo.opportunity(event.companyId(), event.opportunityId());
        if (opp.isEmpty() || !"OPEN".equals(opp.get().status())) {
            return "Não enviado: negócio fechado ou excluído.";
        }
        int max = clamp(cfg.path("maxSends").asInt(2), 1, 5);
        int every = clamp(cfg.path("everyHours").asInt(72), 24, 336);
        FollowUp fresh = new FollowUp(UUID.randomUUID(), event.companyId(), workflow.getId(), event.opportunityId(),
                opp.get().stageId(), opp.get().contactId(), agent, objective, 0, max, every, LocalDateTime.now(),
                null, 0, "ATIVO", null);
        return repo.start(fresh)
                .map(f -> describe(process(f)))
                .orElse("Já existe follow-up por e-mail para este negócio nesta etapa.");
    }

    public FollowUp process(FollowUp f) {
        FollowUp next = step(f);
        repo.save(next);
        return next;
    }

    private FollowUp step(FollowUp f) {
        if (!repo.workflowActive(f.companyId(), f.workflowId())) {
            return f.stopped(WORKFLOW_OFF);
        }
        if (f.agentProfileId() == null) {
            return f.stopped(AGENT_GONE);
        }
        Optional<OpportunityState> opp = repo.opportunity(f.companyId(), f.opportunityId());
        if (opp.isEmpty() || !"OPEN".equals(opp.get().status())) {
            return f.stopped(DEAL_CLOSED);
        }
        if (!opp.get().stageId().equals(f.stageId())) {
            return f.stopped(STAGE_CHANGED);
        }
        UUID contact = opp.get().contactId() == null ? f.contactId() : opp.get().contactId();
        Optional<String> blocked = contact == null ? Optional.of("Contato sem e-mail.")
                : aiEmail.blockedReason(f.companyId(), contact);
        if (blocked.isPresent()) {
            return f.stopped(NO_MAIL_REASON.equals(blocked.get()) ? NO_COMPANY_MAIL : CONTACT_BLOCKED);
        }
        try {
            EmailDraft draft = aiEmail.draft(f.companyId(), f.agentProfileId(), f.objective(), contact,
                    f.opportunityId(), f.lastSubject());
            aiEmail.send(f.companyId(), contact, draft);
            activities.create(f.companyId(), new CreateActivityRequest(contact, f.opportunityId(), ActivityType.EMAIL,
                    draft.subject(), draft.body() + "\n\n(E-mail automático do workflow)", LocalDateTime.now()),
                    SYSTEM_ACTOR);
            return f.sent(draft.subject(), LocalDateTime.now());
        } catch (EmailBlockedException e) {
            return f.stopped(CONTACT_BLOCKED);
        } catch (MailNotConfiguredException e) {
            return f.stopped(NO_COMPANY_MAIL);
        } catch (RuntimeException e) {
            return f.failures() + 1 >= MAX_FAILURES ? f.stopped(AI_FAILED) : f.failed(LocalDateTime.now());
        }
    }

    private static String describe(FollowUp f) {
        return switch (f.status()) {
            case "PARADO" -> "Follow-up por e-mail parado: " + f.stopReason();
            case "CONCLUIDO" -> "E-mail enviado (" + f.sends() + "/" + f.maxSends() + "): " + f.lastSubject();
            default -> "E-mail enviado (" + f.sends() + "/" + f.maxSends() + "): " + f.lastSubject()
                    + "; próximo em " + f.everyHours() + "h se o negócio continuar parado.";
        };
    }

    private JsonNode read(String json) {
        try {
            return mapper.readTree(json == null ? "{}" : json);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return mapper.createObjectNode();
        }
    }

    private static UUID uuid(JsonNode cfg, String field) {
        try {
            String v = cfg.path(field).asText(null);
            return v == null || v.isBlank() ? null : UUID.fromString(v);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
```

(Conferir o nome do ator de sistema usado no runner — `SYSTEM_ACTOR` em `WorkflowActionRunner` — e reaproveitar o mesmo valor. Conferir o pacote/assinatura de `CreateActivityRequest` usada em `WorkflowActionRunner.executeCreateActivity`.)

`WorkflowActionRunner`: injetar `AiEmailFollowUpService` por setter opcional e

```java
case SEND_AI_EMAIL -> aiEmailFollowUps == null ? "Não enviado: e-mail indisponível."
        : aiEmailFollowUps.start(workflow, action.getConfig(), event);
```

O `start` roda no tenant do evento (o runner já está com `TenantContext` da empresa); depois de `start`, restaurar o tenant como `executeSendWhatsApp` faz (`finally { TenantContext.setCompanyId(event.companyId()); }`).

`AiEmailFollowUpScanner`:

```java
/** De 15 em 15 min: envia os follow-ups por e-mail vencidos (até 50 por empresa por rodada). */
@Component
public class AiEmailFollowUpScanner {

    static final int PER_COMPANY = 50;
    private static final Logger log = LoggerFactory.getLogger(AiEmailFollowUpScanner.class);

    private final AiEmailFollowUpRepository repo;
    private final AiEmailFollowUpService service;

    public AiEmailFollowUpScanner(AiEmailFollowUpRepository repo, AiEmailFollowUpService service) {
        this.repo = repo;
        this.service = service;
    }

    @Scheduled(cron = "${workflow.ai-email.cron:0 */15 * * * *}")
    public void run() {
        for (UUID companyId : repo.dueCompanies()) {
            try {
                TenantContext.setCompanyId(companyId);
                for (AiEmailFollowUpRepository.FollowUp f : repo.due(companyId, PER_COMPANY)) {
                    try {
                        service.process(f);
                    } catch (RuntimeException e) {
                        log.warn("Follow-up por e-mail falhou (company={}, followUp={}): {}",
                                companyId, f.id(), e.getMessage());
                    }
                }
            } finally {
                TenantContext.clear();
            }
        }
    }
}
```

(Se os outros scanners usam um lock distribuído — `grep -n "SchedulerLock\|ShedLock" backend/src/main/java/com/becommerce/crm/automation/workflow/infrastructure/scheduler/WorkflowStalledOpportunityScanner.java` —, aplicar o mesmo aqui.)

`WorkflowService`:
- Na validação de create/update (perto de `validateAtLeastOneAction`):

```java
private void validateAiEmail(TriggerEvent trigger, List<WorkflowActionRequest> actions) {
    for (WorkflowActionRequest a : actions) {
        if (a.actionType() != ActionType.SEND_AI_EMAIL) {
            continue;
        }
        if (trigger != TriggerEvent.OPPORTUNITY_STALLED && trigger != TriggerEvent.OPPORTUNITY_STAGE_CHANGED
                && trigger != TriggerEvent.OPPORTUNITY_CREATED) {
            throw new WorkflowValidationException("O e-mail da IA só funciona com gatilho de negócio.");
        }
        JsonNode cfg = readConfig(a.config());
        if (cfg.path("agentProfileId").asText("").isBlank()) {
            throw new WorkflowValidationException("Escolha o agente que escreve o e-mail.");
        }
        if (cfg.path("objective").asText("").isBlank()) {
            throw new WorkflowValidationException("Escreva o objetivo do e-mail.");
        }
    }
}
```

(ver o tipo real de `WorkflowActionRequest.config()` — String JSON ou Map — e ajustar `readConfig`.)
- Em `activate`, antes de `workflow.activate()`: se alguma ação `SEND_AI_EMAIL` tiver config sem `previewedAt` → `throw new WorkflowValidationException("Gere uma amostra do e-mail antes de ativar.")`.
- `emailPreview`:

```java
public AiEmailService.Sample emailPreview(UUID companyId, EmailPreviewRequest r) {
    try {
        TenantContext.setCompanyId(companyId);
        UUID[] pick = jdbc.query("""
                SELECT o.contact_id, o.id FROM opportunities o JOIN stages s ON s.id = o.stage_id
                 WHERE o.company_id = ? AND o.status = 'OPEN' AND o.contact_id IS NOT NULL
                   AND (CAST(? AS text) IS NULL OR s.name = ?)
                 ORDER BY o.updated_at DESC LIMIT 1""",
                (rs, n) -> new UUID[] {rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)},
                companyId, r.stageName(), r.stageName()).stream().findFirst().orElse(new UUID[] {null, null});
        return aiEmailService.sample(companyId, r.agentProfileId(), r.objective(), pick[0], pick[1]);
    } finally {
        TenantContext.clear();
    }
}
```

`WorkflowController`: `@PostMapping("/api/v1/companies/{companyId}/workflows/email-preview")` com a mesma autorização do create, recebendo `EmailPreviewRequest` e devolvendo o `Sample`.

- [ ] **Step 5: Rodar e ver passar**

Run: `cd backend && mvn -q -o test -Dtest='AiEmailFollowUpServiceTest,WorkflowServiceTest,WorkflowActionRunnerTest'` → PASS. Depois `mvn -q -o test-compile`.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/becommerce/crm/automation/workflow backend/src/test/java/com/becommerce/crm/automation/workflow
git commit -m "feat(workflows): follow-up por e-mail da IA com limite, paradas e amostra"
```

---

### Task 8: Follow-up por e-mail no Workflow (front) e agentes de e-mail

**Files:**
- Modify: `frontend-refine/src/features/automation/workflows/types/workflow.types.ts:32` (`| "SEND_AI_EMAIL"`)
- Modify: `frontend-refine/src/features/automation/workflows/schemas/workflow.schema.ts:45,141,179` (tipo, validação, config)
- Modify: `frontend-refine/src/features/automation/workflows/components/workflow-form/ActionBuilder.tsx:101` (campos da ação)
- Create: `frontend-refine/src/features/automation/workflows/components/workflow-form/AiEmailActionFields.tsx`
- Modify: `frontend-refine/src/features/automation/workflows/services/*.ts` + hooks (`emailPreview`)
- Modify: `frontend-refine/src/features/automation/agents/types/agents.types.ts` (`AgentCategory` + `"EMAIL"`, `CATEGORY_LABELS.EMAIL = "E-mail"`)
- Modify: `frontend-refine/src/features/automation/agents/components/MyAgentsTab.tsx`, `detail/AgentDetailPage.tsx` (agente de e-mail: sem "Vincular número"; mostra "Usado em campanhas e workflows")
- Test: `frontend-refine/src/__tests__/features/automation/workflows/ai-email-action.test.tsx`, ajuste em `frontend-refine/src/__tests__/features/automation/agents/agents.test.tsx`

**Interfaces:**
- Consumes: Task 7 — `POST /api/v1/companies/{companyId}/workflows/email-preview` `{agentProfileId, objective, stageName?}` → `{contactName, subject, body}`; config da ação `{agentProfileId, objective, maxSends, everyHours, previewedAt}`. Task 6 — `EmailSamples` / `EmailSample`.
- Produces: `AiEmailActionFields({ index, control, setValue, stageName })`.

- [ ] **Step 1: Testes que falham**

```tsx
import { describe, it, expect, vi } from "vitest";
import { buildWorkflowRequest, workflowSchema } from "@/features/automation/workflows/schemas/workflow.schema";

describe("ação SEND_AI_EMAIL", () => {
  const base = { name: "Follow-up", trigger: "OPPORTUNITY_STALLED", stalledAfterHours: 72, conditions: [] };

  it("exige agente e objetivo", () => {
    const r = workflowSchema.safeParse({ ...base, actions: [{ actionType: "SEND_AI_EMAIL", agentProfileId: "", objective: "" }] });
    expect(r.success).toBe(false);
  });

  it("monta a config com limites e a amostra", () => {
    const req = buildWorkflowRequest({
      ...base,
      actions: [{ actionType: "SEND_AI_EMAIL", agentProfileId: "a1", objective: "Retomar", maxSends: 2, everyHours: 72, previewedAt: "2026-12-20T10:00:00" }],
    });
    expect(JSON.parse(req.actions[0].config)).toEqual({
      agentProfileId: "a1", objective: "Retomar", maxSends: 2, everyHours: 72, previewedAt: "2026-12-20T10:00:00",
    });
  });
});
```

(Usar os nomes reais exportados pelo `workflow.schema.ts` — `grep -n "^export" workflow.schema.ts` — no lugar de `workflowSchema`/`buildWorkflowRequest`, e o formato real da config — string JSON ou objeto.)

Mais um teste de componente: `AiEmailActionFields` com o hook de amostra mockado; clicar em "Gerar amostra" mostra o assunto e grava `previewedAt` (via `setValue`).

No `agents.test.tsx`: um agente com `category: "EMAIL"` na lista não mostra "Vincular número" no menu.

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd frontend-refine && npx vitest run src/__tests__/features/automation/workflows/ai-email-action.test.tsx src/__tests__/features/automation/agents/agents.test.tsx` → FAIL.

- [ ] **Step 3: Implementar**

`workflow.schema.ts`: `"SEND_AI_EMAIL"` na lista da linha 45; campos opcionais `agentProfileId`, `objective`, `maxSends`, `everyHours`, `previewedAt` no item de ação; na validação (perto da linha 141):

```ts
if (a.actionType === "SEND_AI_EMAIL") {
  if (!a.agentProfileId) ctx.addIssue({ code: "custom", path: ["actions", i, "agentProfileId"], message: "Escolha o agente" });
  if (!a.objective?.trim()) ctx.addIssue({ code: "custom", path: ["actions", i, "objective"], message: "Escreva o objetivo" });
}
```

e na montagem da config (perto da linha 179):

```ts
} else if (a.actionType === "SEND_AI_EMAIL") {
  config.agentProfileId = a.agentProfileId;
  config.objective = a.objective?.trim();
  config.maxSends = a.maxSends ?? 2;
  config.everyHours = a.everyHours ?? 72;
  if (a.previewedAt) config.previewedAt = a.previewedAt;
}
```

`AiEmailActionFields.tsx`: select do agente (agentes de categoria `EMAIL` primeiro, de `useAgentsOverview`), `Textarea` do objetivo (placeholder `"Ex.: retomar o orçamento e oferecer ajustar a quantidade"`), `Input type=number` de máximo (1–5) e intervalo em dias (1–14, gravado em horas ×24), botão **Gerar amostra** que chama o hook de amostra com `{agentProfileId, objective, stageName}` e, no sucesso, `setValue(\`actions.${index}.previewedAt\`, new Date().toISOString())` e mostra `<EmailSamples samples={[sample]} />`. Ao mudar agente ou objetivo, `setValue(\`actions.${index}.previewedAt\`, undefined)`. Texto de ajuda: "Para sozinho quando o negócio muda de etapa, é ganho ou perdido, ou o contato pede para sair."

`ActionBuilder.tsx` linha 101: novo ramo `actionType === "SEND_AI_EMAIL" ? <AiEmailActionFields ... /> :` antes do ramo do WhatsApp; rótulo da ação "Enviar e-mail escrito pela IA" no mapa de rótulos do arquivo.

Agentes: `"EMAIL"` em `AgentCategory` e `CATEGORY_LABELS`; em `MyAgentsTab`, esconder o item "Vincular número" quando `agent.category === "EMAIL"`; no detalhe, trocar o resumo de canal por "Usado em campanhas e workflows".

- [ ] **Step 4: Selo "Não recebe e-mails" no contato**

Backend: a resposta do contato ganha `emailOptOutAt` (`grep -rn "record ContactResponse" backend/src/main/java` e o mapeamento do repositório de contatos lendo `email_opt_out_at`), e o `PATCH`/`PUT` do contato aceita `"emailOptIn": true`, que executa `UPDATE contacts SET email_opt_out_at = NULL WHERE company_id = :c AND id = :id` (com a mesma permissão de editar contato). Teste no `ContactServiceTest` existente:

```java
@Test
void emailOptInClearsTheOptOut() {
    service.update(companyId, contactId, requestWithEmailOptIn(true), actor);
    verify(jdbc).update(contains("email_opt_out_at = NULL"), anyMap());
}
```

Front: no cabeçalho/painel do contato (`grep -rln "consent" frontend-refine/src/features/masterdata/contact`), quando `contact.emailOptOutAt` vier preenchido:

```tsx
{contact.emailOptOutAt && (
  <div className="flex items-center gap-2 text-xs text-muted-foreground">
    <Badge variant="outline">Não recebe e-mails desde {formatDate(contact.emailOptOutAt)}</Badge>
    <Button variant="link" size="sm" onClick={() => updateContact.mutate({ id: contact.id, emailOptIn: true })}>
      Voltar a receber
    </Button>
  </div>
)}
```

(`formatDate` e o hook de atualização são os que o painel já usa.) Teste vitest: com `emailOptOutAt` aparece o selo; clicar em "Voltar a receber" chama a mutation com `emailOptIn: true`.

- [ ] **Step 5: Rodar e ver passar**

Run: `cd frontend-refine && npx vitest run src/__tests__/features/automation/workflows src/__tests__/features/automation/agents src/__tests__/features/automation/campaigns src/__tests__/features/masterdata/contact` → PASS; `npx tsc --noEmit -p .`; `npx eslint` e `npx prettier --check --end-of-line auto` nos arquivos tocados.

- [ ] **Step 6: Commit**

```bash
git add frontend-refine/src backend/src
git commit -m "feat(workflows): ação de e-mail da IA com amostra; agentes de e-mail; selo no contato"
```

---

### Task 9: Fechamento

- [ ] **Step 1:** `cd backend && mvn -q -o test-compile` limpo; passar ao usuário o comando `mvn test` (regra do projeto).
- [ ] **Step 2:** `cd frontend-refine && npx vitest run src/__tests__/features/automation src/__tests__/app` e `npx tsc --noEmit -p .`.
- [ ] **Step 3:** Conferir a V221 de novo contra colisão de nomes e RLS (o E2E da CI é o primeiro Postgres real).
- [ ] **Step 4:** Descrição do PR com: nova variável nenhuma (usa `TENANT_SECRET_KEY` e `app.mail.frontend-base-url`); bloco nginx a aplicar na VPS; como testar na Praia (configurar e-mail da empresa, criar a Eva, campanha de e-mail para um contato de teste, workflow "Orçamento enviado parado 72h").

## Self-Review

- Spec coverage: Eva/categoria (T1), migration (T1), público por e-mail (T5), descadastro (T2), redator (T3), envio/HTML/List-Unsubscribe (T4), disparador e trava de amostra da campanha (T5/T6), ação + scanner + paradas + atividade + amostra + trava de ativar (T7/T8), telas de agentes (T8), página pública (T2), selo "Não recebe e-mails" no contato (T8 Step 4).
- Placeholders: os pontos marcados "conferir" pedem um `grep` com o comando exato porque dependem de nomes de colunas/métodos que variam no projeto; nenhum passo tem "TBD".
- Tipos: `EmailDraft(subject, body)`, `AiEmailService.Sample(contactName, subject, body)`, `FollowUp` e `OpportunityState` usados com os mesmos nomes nas Tasks 3–8.
