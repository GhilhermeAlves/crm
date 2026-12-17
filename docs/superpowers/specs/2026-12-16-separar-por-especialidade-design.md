# Separar os dados por especialidade na mesma empresa

## Objetivo
Trocar a especialidade da empresa (`companies.segment`) troca todo o conjunto de dados visível: todas as
telas, buscas e relatórios mostram só os registros da especialidade ativa. Voltar à anterior traz tudo de
volta. Nada é apagado. Pacientes também são separados: quem trata nas duas tem dois cadastros.

## Decisões do usuário (16/12/2026)
- Vale para todas as telas, não só conversas, anamnese, agenda e funil.
- Cadastro de paciente é por especialidade.
- Um WhatsApp por empresa: o canal não é separado; a mensagem entra na especialidade ativa.
- Sem seletor de especialidade e sem "Todas": o dono do CRM troca de empresa pelo perfil, como hoje, e vê a
  especialidade ativa da empresa em que entrou.
- Os dados atuais da Praia são teste e não precisam de classificação especial.

## Abordagem
Isolamento no banco, ao lado do isolamento por empresa que já existe (184 tabelas com a mesma policy RLS).
- `app.current_segment()`: especialidade da empresa da sessão; NULL sem empresa definida.
- Coluna `segment` nas tabelas de negócio, preenchida por trigger BEFORE INSERT: o código Java não muda nos INSERTs.
- Policy RESTRICTIVE: `(select app.current_segment()) IS NULL OR segment = (select app.current_segment())`.
  O caso NULL preserva os fluxos por token, que continuam limitados pelas policies atuais.
- Carga inicial: cada registro recebe a especialidade atual da empresa.

Alternativas descartadas: filtrar tela por tela (um esquecimento mistura dados) e criar uma empresa por
especialidade (duplicaria usuários, licença e WhatsApp).

## Tabelas que continuam da empresa inteira
Usuários, papéis, permissões e convites; licença e cobrança da licença; dados e configurações gerais da
empresa (e-mail, chaves, integrações, agenda, feriados); canais de WhatsApp e Telegram; saldo e uso de IA;
auditoria; arquivos (`storage_objects`); chat da equipe; contadores de numeração.
Todas as demais são separadas. A lista exata fica na migration, com teste que falha se uma tabela nova com
`company_id` não estiver em nenhum dos dois grupos.

## Pontos de atenção
1. **Unicidade.** Índices de nome, CPF, telefone da conversa, número do prontuário e "padrão" passam a incluir
   `segment`. Os `ON CONFLICT` correspondentes no Java (motivos de fechamento, motivos do funil, relatório
   contábil, SLA) mudam junto. Índices por id ou por evento externo não mudam.
2. **Gatilho de pessoas.** `sync_person_from_contact` procura CPF repetido: roda com o papel da aplicação, então a policy já
   limita a busca à especialidade ativa.
3. **Agendadores.** Funções SECURITY DEFINER (follow-up, campanhas, mensagens e publicações agendadas, fluxos)
   devolvem só itens da especialidade ativa. Os da outra ficam parados até ela voltar.
4. **Pagamento recebido (Asaas).** A baixa precisa achar a cobrança mesmo com a outra especialidade ativa.
   O webhook define `app.segment_override` com a especialidade da cobrança durante a transação.
5. **Agenda.** Sem conflito entre especialidades: cada uma é independente.
6. **Primeira abertura.** Funil, modelos de anamnese e de documentos, catálogo e agente de IA padrão são criados
   para a especialidade nova. A anamnese padrão segue a especialidade (odontológica ou capilar).
7. **Troca na tela de módulos.** Aviso antes de salvar, e os módulos marcados não mudam sozinhos.
8. **Cache do navegador.** Trocar a especialidade limpa as consultas em memória.

## Testes
IT em Postgres real (CI): criar na especialidade A, trocar, não ver, criar igual em B, voltar e ver só A;
cobrir paciente com mesmo CPF, conversa do mesmo telefone, negócio, consulta, lançamento e pagamento recebido
com a outra ativa. Teste da lista de tabelas. O banco local não existe: a validação real é a da CI.

## Entrega
Uma branch (`feature/separar-especialidade`), um deploy só, com backup antes da migration.
