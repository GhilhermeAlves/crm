package com.becommerce.crm.automation.ai.application.template;

import com.becommerce.crm.automation.ai.domain.AgentSettings.AgentIntent;

import java.util.List;
import java.util.Map;

/**
 * Intenções que cada IA pronta já reconhece ao nascer: o que o cliente costuma
 * pedir naquele papel e o que o agente faz. Vão para as regras do agente
 * ({@code AgentGuardrails}) e a pessoa pode editar na aba Intenções.
 */
public final class AgentTemplateIntents {

    private static final AgentIntent FALAR_COM_PESSOA = intent("Falar com uma pessoa",
            "Quando o cliente pede para falar com alguém da equipe",
            List.of("Quero falar com um atendente", "Tem alguém aí?", "Me passa para uma pessoa"),
            "Avisa que vai chamar a equipe e passa a conversa, sem insistir");

    private static final AgentIntent PRECO = intent("Preço e orçamento",
            "Quando o cliente pergunta valor, preço ou quer um orçamento",
            List.of("Quanto custa?", "Qual o valor?", "Me faz um orçamento"),
            "Consulta o catálogo e informa só o preço cadastrado; sem preço cadastrado, pede os detalhes "
                    + "e diz que a equipe envia o orçamento");

    private static final Map<String, List<AgentIntent>> BY_TEMPLATE = Map.ofEntries(
            Map.entry("vendas_sdr", List.of(
                    intent("Interesse em comprar", "Quando um lead novo mostra interesse no produto ou serviço",
                            List.of("Vi o anúncio de vocês", "Quero saber mais", "Tenho interesse"),
                            "Pergunta a necessidade, o prazo e o orçamento, um de cada vez, e registra no funil"),
                    PRECO,
                    intent("Lead qualificado", "Quando já tem necessidade, prazo e orçamento definidos",
                            List.of("Preciso para o mês que vem", "Tenho uns 2 mil para isso"),
                            "Resume o que entendeu e passa para o especialista/vendas"),
                    FALAR_COM_PESSOA)),
            Map.entry("vendas_agendamento", List.of(
                    intent("Marcar reunião", "Quando o cliente quer marcar uma conversa, reunião ou visita",
                            List.of("Quero marcar uma conversa", "Podemos falar amanhã?", "Tem horário essa semana?"),
                            "Consulta os horários livres, oferece até 3 opções e marca o escolhido"),
                    intent("Remarcar ou cancelar", "Quando o cliente não pode no horário marcado",
                            List.of("Preciso remarcar", "Não vou conseguir ir", "Cancela minha reunião"),
                            "Confirma qual horário é e oferece novos horários"),
                    PRECO,
                    FALAR_COM_PESSOA)),
            Map.entry("vendas_recuperacao_orcamento", List.of(
                    intent("Achou caro", "Quando o cliente diz que o orçamento ficou caro",
                            List.of("Achei caro", "Está acima do que pensei", "Tem desconto?"),
                            "Pergunta o que pesou, mostra o valor do que foi orçado e oferece ajustar quantidade ou "
                                    + "opção; desconto só se estiver cadastrado"),
                    intent("Vai pensar", "Quando o cliente adia a decisão",
                            List.of("Vou pensar", "Depois te falo", "Ainda não decidi"),
                            "Pergunta se ficou alguma dúvida e combina quando retomar"),
                    intent("Quer fechar", "Quando o cliente decide seguir com o orçamento",
                            List.of("Pode fechar", "Vamos seguir", "Como faço o pedido?"),
                            "Confirma os itens e passa para a equipe fechar o pedido"),
                    FALAR_COM_PESSOA)),
            Map.entry("vendas_catalogo_loja", List.of(
                    PRECO,
                    intent("Disponibilidade", "Quando o cliente pergunta se tem o produto, tamanho ou cor",
                            List.of("Tem em estoque?", "Vocês fazem esse tema?", "Tem na cor azul?"),
                            "Consulta o catálogo; item personalizado aceita o tema pedido pela pessoa"),
                    intent("Fazer pedido", "Quando o cliente quer comprar",
                            List.of("Quero 50 unidades", "Pode separar para mim", "Como faço para comprar?"),
                            "Confirma itens, quantidades e dados de entrega e registra o pedido"),
                    FALAR_COM_PESSOA)),
            Map.entry("vendas_imobiliaria", List.of(
                    intent("Buscar imóvel", "Quando o cliente procura um imóvel",
                            List.of("Procuro casa de 3 quartos", "Tem apartamento para alugar?"),
                            "Pergunta região, tipo, quartos e faixa de preço e mostra as opções cadastradas"),
                    intent("Agendar visita", "Quando o cliente quer visitar um imóvel",
                            List.of("Quero visitar", "Posso ver o imóvel amanhã?"),
                            "Consulta os horários livres e marca a visita"),
                    FALAR_COM_PESSOA)),
            Map.entry("agenda_clinica", List.of(
                    intent("Marcar consulta", "Quando o paciente quer marcar consulta ou procedimento",
                            List.of("Quero marcar uma consulta", "Tem horário amanhã?"),
                            "Consulta os horários livres, oferece opções e marca o escolhido"),
                    intent("Remarcar ou cancelar", "Quando o paciente não pode no horário marcado",
                            List.of("Preciso remarcar", "Vou faltar"),
                            "Confirma qual consulta é e oferece novos horários"),
                    PRECO,
                    FALAR_COM_PESSOA)),
            Map.entry("agenda_salao", List.of(
                    intent("Marcar horário", "Quando a cliente quer marcar um serviço",
                            List.of("Quero fazer as unhas", "Tem horário sábado?"),
                            "Pergunta o serviço, consulta os horários livres e marca"),
                    intent("Remarcar ou cancelar", "Quando a cliente não pode no horário marcado",
                            List.of("Preciso remarcar", "Não vou conseguir ir"),
                            "Oferece novos horários"),
                    PRECO,
                    FALAR_COM_PESSOA)),
            Map.entry("cobranca_regua_asaas", List.of(
                    intent("Segunda via", "Quando o cliente pede boleto, Pix ou link de pagamento",
                            List.of("Me manda o boleto", "Preciso da segunda via", "Qual o Pix?"),
                            "Localiza a cobrança em aberto e envia o link de pagamento"),
                    intent("Já paguei", "Quando o cliente diz que já pagou",
                            List.of("Já paguei", "Paguei ontem", "Segue o comprovante"),
                            "Agradece, confere a cobrança e, se ainda estiver em aberto, passa para a equipe conferir"),
                    intent("Negociar", "Quando o cliente quer parcelar ou mudar a data",
                            List.of("Posso pagar semana que vem?", "Dá para parcelar?"),
                            "Não negocia: passa para a equipe com o pedido do cliente"),
                    FALAR_COM_PESSOA)),
            Map.entry("atendimento_recepcao", List.of(
                    intent("Dúvida geral", "Quando o cliente pergunta horário, endereço ou como funciona",
                            List.of("Qual o horário de vocês?", "Onde fica?", "Como funciona?"),
                            "Responde com o que está cadastrado e pergunta se pode ajudar em mais algo"),
                    PRECO,
                    FALAR_COM_PESSOA)),
            Map.entry("atendimento_coworking", List.of(
                    intent("Planos e salas", "Quando o cliente pergunta planos, salas ou estações",
                            List.of("Quanto custa uma estação?", "Tem sala de reunião?"),
                            "Mostra os planos cadastrados e oferece uma visita"),
                    intent("Reservar sala", "Quando o cliente quer reservar sala ou estação",
                            List.of("Quero reservar a sala amanhã", "Tem sala livre às 15h?"),
                            "Consulta os horários livres e reserva"),
                    FALAR_COM_PESSOA)),
            Map.entry("atendimento_provedor", List.of(
                    intent("Internet sem sinal", "Quando o cliente está sem internet ou lenta",
                            List.of("Estou sem internet", "A internet está lenta", "Caiu tudo aqui"),
                            "Confere a conexão do cliente, orienta reiniciar o equipamento e abre chamado se continuar"),
                    intent("Segunda via", "Quando o cliente pede a fatura",
                            List.of("Me manda o boleto", "Preciso da fatura"),
                            "Envia a segunda via da fatura em aberto"),
                    FALAR_COM_PESSOA)),
            Map.entry("pos_venda_shopify", List.of(
                    intent("Onde está meu pedido", "Quando o cliente pergunta a entrega",
                            List.of("Cadê meu pedido?", "Qual o rastreio?", "Quando chega?"),
                            "Consulta o pedido e informa a situação e o rastreio"),
                    intent("Troca ou devolução", "Quando o cliente quer trocar ou devolver",
                            List.of("Quero trocar", "Veio errado", "Quero devolver"),
                            "Pede o número do pedido e o motivo e passa para a equipe"),
                    FALAR_COM_PESSOA)),
            Map.entry("email_campanhas", List.of(
                    intent("Convite de campanha", "Quando o objetivo é divulgar uma oferta, novidade ou data",
                            List.of("Kit de fim de ano com 10% até 15/12", "Novos temas de lembrancinhas"),
                            "Liga a oferta ao que a pessoa já comprou ou perguntou e pede uma resposta simples"),
                    intent("Follow-up de orçamento", "Quando o negócio está parado em orçamento ou negociação",
                            List.of("Retomar orçamento enviado", "Cliente sumiu depois da proposta"),
                            "Lembra o que foi orçado, pergunta se ficou alguma dúvida e oferece ajustar"),
                    intent("Pós-venda", "Quando o objetivo é agradecer, pedir avaliação ou indicar",
                            List.of("Pedir avaliação no Google", "Agradecer a compra"),
                            "Agradece pelo nome do produto e faz um único pedido"))),
            Map.entry("pos_venda_csat", List.of(
                    intent("Elogio", "Quando o cliente gostou do atendimento ou do produto",
                            List.of("Ficou lindo!", "Amei", "Gostei muito"),
                            "Agradece e convida a deixar uma avaliação no Google"),
                    intent("Reclamação", "Quando o cliente não gostou de algo",
                            List.of("Veio com defeito", "Não gostei", "Demorou demais"),
                            "Pede desculpas, pergunta o que aconteceu e passa para a equipe resolver"),
                    FALAR_COM_PESSOA)),
            Map.entry("pos_venda_onboarding", List.of(
                    intent("Próximos passos", "Quando o cliente acabou de fechar e pergunta o que vem agora",
                            List.of("E agora?", "Qual o próximo passo?", "Já fechei, como funciona?"),
                            "Explica as próximas etapas e o prazo e se coloca à disposição"),
                    intent("Dúvida de uso", "Quando o cliente tem dúvida sobre o que comprou",
                            List.of("Como eu uso?", "Não entendi como funciona"),
                            "Responde com o que está cadastrado; se não souber, passa para a equipe"),
                    FALAR_COM_PESSOA)),
            Map.entry("cobranca_renovacao", List.of(
                    intent("Renovar", "Quando o cliente quer renovar o contrato",
                            List.of("Quero renovar", "Pode renovar", "Como faço para continuar?"),
                            "Confirma o plano e as condições cadastradas e passa para a equipe formalizar"),
                    intent("Não vai renovar", "Quando o cliente não quer continuar",
                            List.of("Não vou renovar", "Quero cancelar"),
                            "Pergunta o motivo com educação e passa para a equipe"),
                    FALAR_COM_PESSOA)));

    private AgentTemplateIntents() {
    }

    /** Intenções da IA pronta; template sem lista ganha só "Falar com uma pessoa". */
    public static List<AgentIntent> of(String templateCode) {
        return BY_TEMPLATE.getOrDefault(templateCode, List.of(FALAR_COM_PESSOA));
    }

    private static AgentIntent intent(String name, String description, List<String> examples, String action) {
        return new AgentIntent(name, description, examples, action);
    }
}
