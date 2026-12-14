# Roteiro de testes: planos A e B

Branch: `feature/b5-manual-vendas` (contém os dois planos). Nada disto está em produção.

## Plano A: Atendimento

- [ ] **Conversas:** aceite, encaminhe, coloque em espera e finalize com motivo. Teste os filtros e a busca nas mensagens.
- [ ] **Mensagens:** envie e receba foto, áudio e PDF. Use um atalho com `/`, escreva uma anotação e programe um envio.
- [ ] **Iniciar conversa:** teste com um cliente e com um número digitado.
- [ ] **Modelos aprovados (canal oficial):** em Canais, preencha o ID da conta do WhatsApp (WABA) e clique em "Atualizar lista". Use um modelo numa conversa com a janela de 24h fechada.
- [ ] **Prazos:** ligue em Canais e abra um atendimento novo.
- [ ] **Cliente:** confira a ficha, as etiquetas, a autorização de mensagens e o responsável padrão.
- [ ] **Atividades e Agenda:** crie uma atividade e veja o assistente inicial numa empresa sem agenda configurada.
- [ ] **Painel ao vivo:** entre como gestor e arraste uma conversa para alguém. Um atendente não deve ver essa página.
- [ ] **Chat interno:** com dois usuários, teste conversa direta, grupo e não lidas.
- [ ] **Menu:** confira os grupos "Atendimento" e "Canais e campanhas".

## Plano B: Comercial (tela Negociações)

### 1. Quadro
- [ ] Arraste um cartão para outra etapa e recarregue a página: ele continua lá, na mesma posição.
- [ ] Use "Avançar" e "Mover para" no cartão.
- [ ] Busque por título, cliente, telefone e número. Filtre por responsável e por data.
- [ ] Em "Configurar funil" > "Etapas", mude nome, cor, chance e ordem. Preencha os dias para a oportunidade ficar parada.

### 2. Ganhar, perder e reabrir
- [ ] Em "Configurar funil" > "Motivos", cadastre motivos de ganho e de perda.
- [ ] Marque uma oportunidade como perdida (motivo obrigatório) e outra como ganha (só na última etapa).
- [ ] Reabra uma delas: volta para a etapa em que estava.

### 3. Entrada automática de leads
- [ ] A coluna "Novos leads" mostra os leads sem oportunidade. Use "Virar oportunidade" em um e "Descartar" em outro.
- [ ] Em "Configurar funil" > "Entrada automática", ligue a entrada e escreva de um número novo para o canal: entra um lead só, mesmo com várias mensagens.
- [ ] Desligue e escreva de outro número: nada entra por essa regra.

### 4. Ficha da oportunidade
- [ ] Clique no título do cartão, use "Copiar link" e abra o link em outra aba: a ficha abre direto.
- [ ] Na aba "Produtos", inclua dois itens: o valor vira a soma deles.
- [ ] Mude o preço de um desses itens no catálogo: o preço na oportunidade não muda.
- [ ] Confira o histórico, as atividades e a conversa. Quem não tem acesso ao Atendimento não deve ver a conversa.

### 5. Manual de vendas
- [ ] Em Negociações, clique em "Manual de vendas". Escreva uma pergunta, um passo obrigatório, uma objeção e uma oferta. Salve e recarregue.
- [ ] Tente avançar uma oportunidade com o passo pendente: o sistema impede e mostra o que falta. Voltar de etapa continua livre.
- [ ] Abra a ficha, aba "Manual", marque o passo e avance.
- [ ] Coloque uma data de fim passada na oferta: ela some da ficha e continua no manual como "Vencida".
- [ ] No Atendimento, abra a conversa de um cliente com oportunidade aberta: o manual aparece na aba "Negócio" do painel lateral.
- [ ] Entre com alguém sem permissão de editar o funil: essa pessoa lê o manual, mas não altera.

## Bom saber

- Contato e valor continuam obrigatórios na oportunidade.
- Ganhas e perdidas ficam 30 dias no quadro; depois, só em "Concluídas".
- O selo "Parada" só aparece depois de configurar os dias, e a entrada automática vem desligada.
- Se a entrada automática criar a oportunidade direto no funil, é preciso informar um valor inicial.
- Não há exclusão de etapa, nem identificação de lead vindo de anúncio da Meta.

## Se achar um problema

Anote o item, o que fez, o que esperava e o que apareceu (um print ajuda).
