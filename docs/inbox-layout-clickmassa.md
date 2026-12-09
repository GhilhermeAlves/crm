# Inbox no layout da ClickMassa — especificação de adaptação

Data: 09/12/2026 · Referência: painel da ClickMassa (app.mensagem.dev), conta de teste, canal "suporte" (WhatsApp Lite).

Objetivo: levar o layout da tela de WhatsApp da ClickMassa para o Inbox do CRM, reaproveitando a estrutura atual
(`frontend-refine`, Next 14 + Tailwind + Radix/shadcn + React Query) e a feature `features/communication/omnichannel`.

## 1. Como está hoje no CRM

| Arquivo | Papel |
| --- | --- |
| `src/app/(dashboard)/inbox/page.tsx` | Página: grid 300px (lista) + thread, filtra contatos ignorados, diálogo "Ignorar contato" |
| `features/communication/omnichannel/components/ConversationList.tsx` | Lista: telefone, horário, última mensagem, badge de não lidas, botão ignorar |
| `features/communication/omnichannel/components/ChatThread.tsx` | Thread: cabeçalho com modo IA/Humano, "Assumir manualmente"/"Retomar IA", follow-up, bolhas com status, separador de dia, sugestão de resposta com IA |
| `features/communication/omnichannel/types/omnichannel.types.ts` | `Conversation`, `ConversationDetail`, `Message`, `ConversationMode` (AUTOMATIC/HUMAN) |

Já existe e equivale à ClickMassa: takeover humano/IA, follow-up agendado, sugestão de resposta com IA,
contatos ignorados, status da mensagem, separador por dia.

## 2. Layout da ClickMassa (o que copiar)

Três colunas: **menu lateral fino** · **caixa de entrada (~340px)** · **conversa**, com um **painel do contato** recolhível à direita (opcional, fase 3).

### 2.1 Caixa de entrada (coluna da lista)

- Cabeçalho: título "Caixa de entrada", ícone de ajuda (vídeo da tela) e botão `+` (nova conversa).
- Resumo em uma linha: `0 com você · 2 na fila · 0 com a IA` (a fila em laranja quando > 0).
- Barra de busca "Nome ou telefone" com filtro e ordenação; botões "Pesquisar mensagens" e "Selecionar conversas".
- Abas com contador: **Meus · Pendentes · Com a IA · Adiadas · Resolvidos**.
- Item da lista:
  - avatar (foto ou iniciais), **nome do contato** (telefone só se não houver nome), horário relativo ("agora", "3m");
  - ícone de status da última mensagem (✓✓) + prévia de 1 linha;
  - **cronômetro de espera** (verde < 5 min, laranja depois) e badge de não lidas;
  - rodapé: ícone do canal + nome do canal ("suporte") e setor/fila ("Geral");
  - grupos com ícone próprio.
- Estado vazio por aba ("Tudo limpo por aqui").

### 2.2 Conversa (coluna central)

- Cabeçalho: avatar, nome, setor e canal, telefone; chips **"1ª resposta 0 min"**, contador, **"Sem dono"** / nome do atendente; botão **Resolver**.
- Aviso de canal no topo quando algo está bloqueado (ex.: chamadas não liberadas).
- Separador de dia ("Hoje").
- **Marcador de origem** antes das mensagens automáticas: "Atendimento · 09/12/2026, 18:04" e etiqueta **"Fluxo"** (ou "IA") na bolha.
- Rodapé quando a conversa está na fila: "Conversa aguardando atendimento — Aceite para assumir e começar a responder" + botão **Aceitar** no lugar do campo de digitação.

## 3. Mapa: ClickMassa → CRM

| ClickMassa | No CRM hoje | O que fazer |
| --- | --- | --- |
| Abas Meus / Pendentes / Com a IA / Adiadas / Resolvidos | Lista única | Criar `InboxTabs`; derivar a aba de `mode`, `status` e do novo `assigneeId` |
| Resumo "com você · na fila · com a IA" | — | `InboxSummary` com contagens do endpoint de conversas |
| Nome + avatar | Só telefone | Usar o contato vinculado (`contactId`) → nome/foto; fallback telefone |
| Cronômetro de espera | — | `WaitTimer` a partir de `waitingSince` (novo) ou `lastMessageAt` da última INBOUND |
| Canal e setor no item | — | Exibir `channelName` e `queueName` (novos campos) |
| Busca e filtros | — | Busca por nome/telefone no backend (`?q=`), filtro por canal/fila |
| "Sem dono" + Aceitar | "Assumir manualmente" | Renomear para **Aceitar** quando sem dono; ao aceitar, `mode=HUMAN` + `assigneeId=usuário` |
| Botão Resolver | — | `status=CLOSED` + motivo de encerramento (fase 2) |
| Etiqueta "Fluxo"/"IA" na bolha | Bolha só por direção | Novo `Message.origin`: `CONTACT` · `AGENT` · `AI` · `FLOW` · `SYSTEM` |
| Chip "1ª resposta" | — | `firstResponseAt` na conversa |
| Ignorar grupos | Ignorar contato | Flag no canal `ignoreGroups=true` por padrão; IA e fluxo nunca respondem grupo |

## 4. Mudanças de dados (backend + tipos)

```ts
// omnichannel.types.ts — acréscimos
export type ConversationQueueState = "MINE" | "PENDING" | "AI" | "SNOOZED" | "RESOLVED";
export type MessageOrigin = "CONTACT" | "AGENT" | "AI" | "FLOW" | "SYSTEM";

export type Conversation = {
  // ...campos atuais
  contactName: string | null;
  contactAvatarUrl: string | null;
  channelName: string;
  queueName: string | null;      // setor/fila
  assigneeId: string | null;     // null = "Sem dono"
  assigneeName: string | null;
  waitingSince: string | null;   // última INBOUND sem resposta
  firstResponseAt: string | null;
  snoozedUntil: string | null;
  isGroup: boolean;
};

export type Message = {
  // ...campos atuais
  origin: MessageOrigin;
  senderName: string | null;     // nome do atendente ou do fluxo
};
```

Endpoints: `GET /conversations?tab=&q=&channelId=&queueId=` com contagens por aba no retorno;
`POST /conversations/{id}/accept`, `POST /conversations/{id}/resolve`, `POST /conversations/{id}/snooze`.

## 5. Componentes novos

```
features/communication/omnichannel/components/
  inbox/InboxHeader.tsx        // título, ajuda, + nova conversa, resumo
  inbox/InboxSearchBar.tsx     // busca, filtro, ordenação
  inbox/InboxTabs.tsx          // 5 abas com contador (Radix Tabs)
  inbox/ConversationItem.tsx   // avatar, nome, prévia, cronômetro, canal/fila
  inbox/WaitTimer.tsx          // tempo de espera com cor por faixa
  thread/ThreadHeader.tsx      // nome, canal, setor, 1ª resposta, dono, Resolver
  thread/OriginMarker.tsx      // "Atendimento · data" + etiqueta Fluxo/IA
  thread/AcceptBar.tsx         // "Conversa aguardando atendimento" + Aceitar
```

`ConversationList.tsx` passa a usar `ConversationItem`; `ChatThread.tsx` passa a usar `ThreadHeader`,
`OriginMarker` e `AcceptBar` (mantendo follow-up, sugestão de IA e takeover que já existem).

## 6. Fases

1. **Visual sem backend novo:** três colunas, abas (Meus/Pendentes/Com a IA derivadas de `mode` e `unreadCount`), item com avatar/iniciais, cronômetro a partir de `lastMessageAt`, cabeçalho novo.
2. **Dados novos:** `origin` na mensagem, `assigneeId`, `channelName`, `queueName`, Aceitar/Resolver, contagens por aba, busca.
3. **Extras:** Adiadas (snooze), painel do contato à direita, ignorar grupos no canal, pesquisa dentro das mensagens.

## 7. Critérios de aceite

- [ ] Lista mostra nome do contato (ou telefone), prévia, cronômetro, canal e fila.
- [ ] Abas filtram corretamente e mostram o contador.
- [ ] Conversa sem dono mostra a barra "Aceitar"; ao aceitar, vira "Meus" e libera o campo de digitação.
- [ ] Mensagens do fluxo e da IA aparecem com etiqueta própria.
- [ ] "Resolver" move a conversa para Resolvidos.
- [ ] Mensagem de grupo nunca dispara IA nem fluxo.
- [ ] Testes de `ConversationList` e `ChatThread` atualizados (`__tests__/features/communication/omnichannel`).

## 8. Prompt para o Claude Code (fase 1)

> Leia `docs/inbox-layout-clickmassa.md`. Implemente a **Fase 1** no `frontend-refine`: refatore
> `ConversationList` e `ChatThread` para os componentes das seções 5 e 2, sem alterar o backend.
> Derive as abas de `mode` e `unreadCount`, use iniciais como avatar e calcule o cronômetro a partir de
> `lastMessageAt`. Mantenha takeover, follow-up, sugestão de IA e ignorar contato. Atualize os testes
> e rode `npm run typecheck` e `npm test`.
