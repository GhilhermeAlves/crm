# Agente de e-mail: campanhas e follow-up

Data: 2026-12-20 · Status: desenho aprovado (caminho A) · Página do desenho: `2026-12-20-agente-email-design.html`

## Objetivo

Um agente de IA ("Eva · E-mail") que **escreve um e-mail para cada pessoa** e envia pela conta de e-mail
da empresa, em dois usos:

1. **Campanha por e-mail**: o canal E-mail entra nas Campanhas, ao lado do WhatsApp.
2. **Follow-up**: uma ação de Workflow que manda e-mail quando o negócio está parado numa etapa do funil,
   repete até um limite e para sozinho.

Decisões do usuário: texto **um por pessoa**; gatilho **negócio parado na etapa**; envio **sozinho, depois de
ver uma amostra**.

## Fora desta entrega

- Ler respostas por e-mail (não há recebimento IMAP; as respostas chegam na caixa da empresa).
- Rastrear abertura e clique (pixel de rastreio é decisão de LGPD à parte).
- E-mail com anexo (orçamento em PDF).

## 1. Agente e dados

### IA pronta "Eva · E-mail"

- Template `email_campanhas` em `AgentTemplateCatalog`, categoria `VENDAS`, avatar próprio, apps `VENDAS` e
  `CRM`, sem agenda, sem emojis, com intenções próprias em `AgentTemplateIntents`
  (convite de campanha, follow-up de orçamento, pós-venda).
- Persona: redatora comercial; escreve curto (até ~150 palavras), um assunto de até 60 caracteres, um único
  pedido de ação, sem inventar preço/prazo (vale a regra comercial inviolável), assina com o nome da empresa.
- Agente de e-mail **não usa número de WhatsApp**: é o agente de categoria `EMAIL` (nova em
  `AgentProfile.CATEGORIES`; a coluna `category` não tem CHECK no banco, sem migration).
  - Prontidão da categoria `EMAIL`: o bloqueador `NO_CHANNEL` é trocado por `NO_MAIL` ("Configure o e-mail da
    empresa", resolve em Configurações → E-mail); o agente nasce `SO_EM_FLUXOS` (só atua quando chamado por
    campanha ou workflow) e não aparece no vínculo de números.
  - O roteamento do WhatsApp ignora agentes de categoria `EMAIL` (nunca respondem conversa).

### Migration V221 (`V221__ai_email_agent.sql`)

| Tabela | Mudança |
|---|---|
| `campaign_channels` | `agent_profile_id UUID NULL REFERENCES agent_profiles ON DELETE SET NULL`, `objective VARCHAR(1000) NULL`, `previewed_at TIMESTAMP NULL`; `template_id` passa a NULL; CHECK: `channel_type <> 'EMAIL'` exige `template_id`, `channel_type = 'EMAIL'` exige `agent_profile_id` e `objective` |
| `campaign_message_events` | `email_subject VARCHAR(200) NULL` (o endereço é lido do contato na hora do envio, como os dados do modelo de WhatsApp) |
| `contacts` | `email_opt_out_at TIMESTAMP NULL` |
| nova `ai_email_followups` | `id, company_id, workflow_id, opportunity_id, stage_id, contact_id, agent_profile_id, objective, sends INT, max_sends INT, every_hours INT, next_at TIMESTAMP, last_subject VARCHAR(200), failures INT, status VARCHAR(20)` (`ATIVO`,`CONCLUIDO`,`PARADO`), `stop_reason VARCHAR(60)`, `created_at`, `updated_at`; UNIQUE (`workflow_id`,`opportunity_id`,`stage_id`) — as ações do workflow são recriadas a cada salvamento, por isso a chave não usa o id da ação e o registro guarda agente e objetivo |

Todas as tabelas novas/alteradas com RLS de tenant (e `segment` onde a tabela já tem), GRANT ao usuário da
aplicação e nomes conferidos contra colisão (não há banco local: o E2E da CI é o primeiro Postgres real).

### Público por e-mail

- `AudienceResolver.resolve` ganha o parâmetro de canal. Com canal E-mail, o filtro padrão é `onlyWithEmail`
  (`c.email` não vazio e `c.email_opt_out_at IS NULL`); quem tem consentimento de mensagens recusado também
  sai (`MessagingConsentPolicy`).

### Descadastro

- Rodapé de todo e-mail: "Não quer mais receber nossos e-mails? Clique aqui".
- Link `https://<app>/descadastro?t=<token>`; token = base64url(`companyId:contactId`) + HMAC-SHA256 com
  `TENANT_SECRET_KEY` (já existe em produção). Sem tabela, sem expiração.
- `POST /public/email/unsubscribe` (sem login) valida o HMAC e grava `email_opt_out_at`; idempotente.
  A página pública do front confirma ("Pronto, você não vai mais receber nossos e-mails").
- Bloqueia **só o e-mail**; WhatsApp continua liberado.

## 2. Escrita e envio

### Redator (`AiEmailWriter`, em `automation/ai/application/email`)

`EmailDraft write(UUID companyId, UUID agentProfileId, String objective, UUID contactId, UUID opportunityId)`

- Configuração do agente igual ao atendimento: `AgentProfile.applyTo` + `AgentGuardrails.apply` (persona,
  regras invioláveis, assuntos proibidos, intenções, tom, tamanho).
- Contexto: nome e empresa do contato; negócio (aberto mais recente do contato, ou `opportunityId`): pipeline,
  etapa, valor, produtos; últimas 10 mensagens do WhatsApp do contato; nome da empresa remetente; objetivo.
- Catálogo: até 20 itens ativos (nome, preço, descrição curta) entram no contexto; sem ferramentas na escrita.
- Saída exigida em JSON `{"assunto": "...", "corpo": "..."}` (corpo em texto com parágrafos); parse
  tolerante (bloco ```json, campos ausentes → erro). Assunto cortado em 120, corpo em 4000.
- HTML montado pelo sistema: parágrafos escapados + rodapé de descadastro + assinatura (nome do remetente).
- Uso cobrado na carteira: `AiUsageSource.AGENT`, feature `agent.email`, referência ao agente.
- Falha da IA → exceção `EmailDraftException` (quem chama decide: campanha marca o destinatário como falha com
  tentativa; follow-up reagenda em 1 h até 3 falhas e depois para com `stop_reason = FALHA_IA`).

### Envio (`CompanyMailService.sendMarketing`)

- Novo método público: `sendMarketing(companyId, to, subject, html, replyTo)` usando a conta SMTP da empresa
  (`send(...)` existente), remetente = nome configurado da empresa, `Reply-To` = e-mail da empresa,
  cabeçalho `List-Unsubscribe` com o link.
- Sem conta configurada → `MailNotConfiguredException`.

### Disparador de campanha (`EmailCampaignDispatcher implements CampaignChannelDispatcher`)

- `supports("EMAIL")`. `SendCommand` ganha `recipientId`, `email`, `subject`, `htmlBody` (campos opcionais;
  WhatsApp continua usando `to`/`body`).
- `CampaignExecutionService`:
  - Canal `EMAIL`: não busca template; snapshot = `"email:" + objective`; eventos criados com
    o destinatário de sempre; o endereço vem de `audienceResolver.findProfile(...).email()` no envio.
  - `sendOne` escolhe o disparador pelo `channel_type` do canal da campanha (hoje está fixo em WHATSAPP —
    corrigir), gera o rascunho pelo `AiEmailWriter`, grava `email_subject` e envia.
  - Mesmo throttle, mesmos estados (`PENDING/SENT/FAILED`, retry) e contadores: métricas sem mudança.
- Antes de agendar/disparar uma campanha de e-mail: SMTP configurado e `previewed_at` preenchido; senão erro
  409 com a mensagem do que falta.

## 3. Follow-up nos Workflows

### Ação `SEND_AI_EMAIL`

- `ActionType.SEND_AI_EMAIL`, config JSON: `{"agentProfileId", "objective", "maxSends" (1–5, padrão 2),
  "everyHours" (24–336, padrão 72), "previewedAt"}`.
- Válida só em workflows com gatilho de negócio (`OPPORTUNITY_STALLED`, `OPPORTUNITY_STAGE_CHANGED`,
  `OPPORTUNITY_CREATED`); na validação do workflow.
- Execução (`WorkflowActionRunner`): cria (ou reaproveita, pelo UNIQUE) um `ai_email_followups` com
  `next_at = agora` e chama o envio imediato do primeiro e-mail.
- `AiEmailFollowUpScanner` (`@Scheduled`, a cada 15 min, por empresa com follow-up ativo):
  para cada registro `ATIVO` com `next_at <= agora`:
  1. Confere as paradas (abaixo); se alguma vale → `PARADO` com o motivo.
  2. Gera o rascunho (objetivo + "este é o envio N de M; não repita o e-mail anterior", com o assunto anterior),
     envia, registra atividade `EMAIL` no negócio (assunto e corpo, origem "Workflow <nome>"), incrementa
     `sends`; se `sends = max_sends` → `CONCLUIDO`, senão `next_at = agora + every_hours`.
- Paradas: negócio mudou de etapa (`stage_id` diferente); negócio ganho/perdido/excluído; contato sem e-mail,
  descadastrado ou com consentimento recusado; SMTP removido; workflow desativado/excluído; agente excluído.

### Amostra antes de ligar

- `POST /api/v1/companies/{cid}/workflows/email-preview` com `{agentProfileId, objective, stageName?}`
  (sem estado: o formulário ainda pode não estar salvo). Escolhe um negócio aberto da etapa (ou o mais
  recente); sem nenhum, usa um contato fictício "Maria (exemplo)". Devolve `{assunto, corpo, contato}`;
  o formulário grava `previewedAt` na config da ação.
- Ativar um workflow com `SEND_AI_EMAIL` sem `previewedAt` → 409 "Gere uma amostra do e-mail antes de ativar".
- Mudar agente ou objetivo da ação limpa `previewedAt`.

## 4. Telas

- **Campanha** (formulário existente): canal WhatsApp | **E-mail**. Com E-mail: escolha do agente (agentes
  `EMAIL` primeiro, Eva sugerida), objetivo (textarea com exemplos), público "só com e-mail" (contagem),
  botão **Ver 3 amostras** (3 destinatários reais do público; cards com assunto e corpo) — habilita o
  Disparar/Agendar. Sem SMTP: aviso com link para Configurações → E-mail.
- **Workflow**: ação "Enviar e-mail escrito pela IA" com agente, objetivo, máximo de envios, intervalo e
  **Gerar amostra** (card com o e-mail e o negócio usado). Na lista de execuções, os follow-ups ativos com
  envios N/M e o motivo de parada.
- **Agentes**: a Eva aparece nas IAs prontas; agente de categoria `EMAIL` mostra "Usado em campanhas e workflows" no lugar
  de "Vincular número".
- **Página pública** `/descadastro`: confirma ou explica link inválido.
- **Contato**: selo "Não recebe e-mails desde DD/MM" e botão para desfazer (com permissão de editar contato).

## Erros e limites

- Sem SMTP: campanha e ação não ativam (409) e o scanner para o follow-up com `SEM_EMAIL_EMPRESA`.
- IA sem saldo/chave: o erro da carteira vira falha do destinatário (campanha) ou reagendamento (follow-up).
- Throttle da campanha vale também para e-mail; o scanner envia no máximo 50 e-mails por empresa por rodada.
- Corpo da IA é texto: escapado antes de virar HTML (nada de HTML da IA no e-mail).

## Testes

Backend:
- `AiEmailWriterTest`: monta contexto (contato, negócio, mensagens), aplica guardrails, parse do JSON (com e
  sem bloco de código, campo faltando), corte de tamanho, escape no HTML e rodapé.
- `EmailCampaignDispatcherTest`: sem SMTP, descadastrado, consentimento recusado, envio ok com
  `List-Unsubscribe`.
- `CampaignExecutionServiceTest`: canal EMAIL sem template, escolha do disparador pelo canal, falha da IA vira
  retry/falha, bloqueio sem `previewed_at`.
- `AiEmailFollowUpScannerTest`: cada parada, limite de envios, intervalo, reaproveitamento pelo UNIQUE.
- `UnsubscribeTokenTest` e controller público: HMAC válido/inválido, idempotência.
- `AgentProfileServiceTest`: prontidão da categoria EMAIL; `AgentRoutingService` ignora agente de categoria EMAIL.
- `AgentTemplateCatalogTest`: Eva com categoria EMAIL e intenções.

Front (vitest):
- Formulário de campanha com canal E-mail (agente, objetivo, amostras habilitando o disparo).
- Ação do workflow (campos, gerar amostra, bloqueio de ativar).
- Página de descadastro (sucesso e link inválido).

## Ordem de entrega

1. Migration + categoria EMAIL + Eva + prontidão/roteamento.
2. Redator + envio SMTP de marketing + descadastro.
3. Campanha por e-mail (backend + tela + amostras).
4. Ação de workflow + scanner + amostra (backend + tela).
