# Assistente da conta — plano

**Spec:** `docs/superpowers/specs/2026-12-17-assistente-da-conta-design.md`
**Execução:** na própria sessão, sem subagentes; sem push, Docker ou VPS.

- [x] 1. Migration `V211__account_assistant.sql` (colunas, 4 tabelas, RLS, GRANT, especialidade).
- [x] 2. Chat: custo, fontes, "não soube", avaliação e base própria (`AiAssistantService`, `AiMessage`, ledger).
- [x] 3. Métricas: porta `AssistantMetricsRepository` e implementação JDBC; ferramentas de leitura do chat.
- [x] 4. Hoje / Para crescer: `AssistantTodayService` e descartes.
- [x] 5. Relatório: `AssistantReportService` (semana/mês, perguntas, números da conta).
- [x] 6. Conversas antigas: `ConversationAnonymizer`, `AssistantHistoryService`.
- [x] 7. `AccountAssistantController` em `/api/v1/ai/assistant/*`.
- [x] 8. Frontend: casca, 4 abas, `/assistant` redireciona, menu, botão flutuante.
- [x] 9. Testes, Checkstyle, Prettier, tsc, build, commit.
- [ ] 10. 2º prompt: conferir item a item, sem `max-w-*`/`container`/`mx-auto` nas 4 abas.
