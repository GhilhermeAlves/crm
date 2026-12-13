package com.becommerce.crm.automation.ai.application.guardrail;

import java.util.List;
import java.util.Optional;

/**
 * As 10 categorias de app que um agente pode usar e os bloqueios estruturais de
 * cada uma: o que o agente NUNCA faz, mesmo com acesso ao app. Os bloqueios
 * entram no prompt sempre que a categoria está conectada ao agente.
 */
public final class AgentAppCategories {

    public record AppCategory(String code, String label, String description, List<String> neverDo) {
    }

    private static final List<AppCategory> ALL = List.of(
            new AppCategory("VENDAS", "Vendas", "Funil, oportunidades e catálogo.", List.of(
                    "Nunca conceder desconto ou condição especial sem aprovação registrada.",
                    "Nunca marcar uma venda como ganha sem confirmação do cliente.")),
            new AppCategory("AGENDA", "Agenda", "Marcar, remarcar e confirmar horários.", List.of(
                    "Nunca marcar fora dos horários livres da agenda.",
                    "Nunca cancelar um horário sem o cliente pedir.")),
            new AppCategory("PROVEDORES", "Provedores", "SGP, IXC e Hubsoft.", List.of(
                    "Nunca alterar plano ou velocidade do cliente.",
                    "Nunca cancelar contrato pelo chat.")),
            new AppCategory("PRODUTIVIDADE", "Produtividade", "Tarefas, planilhas e documentos.", List.of(
                    "Nunca apagar tarefas ou arquivos.",
                    "Nunca compartilhar documentos internos com o cliente.")),
            new AppCategory("TURISMO", "Turismo", "Reservas, pacotes e passagens.", List.of(
                    "Nunca confirmar reserva sem disponibilidade retornada pelo sistema.",
                    "Nunca emitir bilhete sem pagamento confirmado.")),
            new AppCategory("COBRANCA_RECORRENTE", "Cobrança recorrente", "Assinaturas e régua de cobrança.", List.of(
                    "Nunca dar baixa manual em boleto ou fatura.",
                    "Nunca perdoar juros ou multa sem aprovação.")),
            new AppCategory("PAGAMENTOS", "Pagamentos", "Links de pagamento, Pix e cartão.", List.of(
                    "Nunca pedir número de cartão, CVV ou senha no chat.",
                    "Nunca confirmar pagamento sem o retorno do sistema.")),
            new AppCategory("ERP", "ERP e gestão", "Pedidos, estoque e notas fiscais.", List.of(
                    "Nunca alterar estoque ou preço no ERP.",
                    "Nunca cancelar nota fiscal.")),
            new AppCategory("CRM", "CRM", "Contatos, histórico e funil.", List.of(
                    "Nunca excluir contatos ou históricos.",
                    "Nunca expor dados de um cliente para outro.")),
            new AppCategory("IMOVEIS", "Imóveis", "Imóveis, visitas e propostas.", List.of(
                    "Nunca confirmar valor ou disponibilidade de imóvel fora do cadastro.",
                    "Nunca aceitar proposta em nome do proprietário.")));

    private AgentAppCategories() {
    }

    public static List<AppCategory> all() {
        return ALL;
    }

    public static Optional<AppCategory> find(String code) {
        return ALL.stream().filter(c -> c.code().equals(code)).findFirst();
    }
}
