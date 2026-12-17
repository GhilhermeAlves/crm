# Assistente da conta — desenho

Aprovado em 2026-12-17. Evolui o assistente interno (antes em `/assistant`) para `/assistente`, com 4 abas.

## Decisões
- O assistente interno atual é evoluído: chat, ações com confirmação, carteira e histórico são reaproveitados.
  No Telegram e no botão flutuante o nome continua Léo; no menu e nas telas é "Assistente da conta".
- Nada é compartilhado com os agentes de WhatsApp: a base de conhecimento do assistente é a tabela
  `assistant_knowledge`, nunca `ai_knowledge_documents`, `agent_config` ou `omnichannel_flows`.
- CSAT e metas não existem no CRM: os blocos mostram estado vazio, sem número e sem link.
- Os itens aprovados em "Conversas antigas" entram só em `assistant_knowledge`.
- Largura total nas 4 abas; na Conversa, altura total com a entrada no rodapé.

## Dados (V211)
- `ai_messages`: `cost_brl`, `sources`, `unanswered`, `feedback`, `feedback_at`.
- `assistant_dismissals` (por usuário), `assistant_history_consents`, `assistant_history_suggestions`,
  `assistant_knowledge`: RLS FORCE, GRANT e separação por especialidade quando a V210 existir.
- A V210 (separação por especialidade) precisa ser publicada antes da V211.

## Regras de contagem
- Tarefas: mesma visão da tela de Tarefas (equipe toda para quem tem `task:read`). Prioridade Alta conta só
  como priorizada; atrasada é vencida sem prioridade Alta; teto de 500.
- Clientes esperando: conversa aberta, fora de grupo, não adiada, com `waiting_since`. Quem não tem
  `omnichannel:update` vê as próprias e as sem responsável.
- Negócio parado: prazo da etapa, senão o do funil, senão 7 dias; prazo zero desliga.
  O quadro do funil não tem esse padrão de 7 dias: sem prazo configurado, ele não marca ninguém como parado.
  Por isso "Ver os negócios parados" abre o funil sem o filtro, que poderia vir vazio.
- Clientes respondidos: resposta de pessoa ou agente de IA logo depois de mensagem do cliente; fluxo,
  campanha e sistema não contam; cada cliente uma vez.
- Negócios retomados: mudaram de etapa depois de passar do prazo de parado.
- Ações do assistente: executadas após confirmação; saem as que tiveram o registro apagado ou cancelado.
  Campanhas e fluxos ficam em zero porque o assistente ainda não os cria.
- Todos os números do Relatório e da aba Hoje vêm de SQL, sem chamada de IA.

## Conversas antigas (LGPD)
- Autoriza quem tem `ai:agent-config` (o CRM_ADMIN sempre tem).
- Até 10 conversas dos últimos 90 dias, anonimizadas antes do envio ao provedor; o texto não é gravado.
- Guarda-se quem autorizou, quando, quantas foram lidas, custo e as sugestões para aprovação uma a uma.
- A anonimização é por regras: um nome citado no meio da frase pode escapar.
- Com carteira configurada e crédito menor que o custo estimado, a autorização é recusada também no backend.

## Testes
Unitários (regras, anonimização, descartes, serviço), integração com o esquema real (CI) e Vitest nas telas.
