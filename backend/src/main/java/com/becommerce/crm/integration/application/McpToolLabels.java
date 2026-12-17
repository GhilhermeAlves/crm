package com.becommerce.crm.integration.application;

import java.util.List;

/**
 * Nome, área e explicação em português das ferramentas do servidor MCP. O {@code name} técnico
 * continua sendo o identificador: está salvo nas empresas e é o que os assistentes chamam.
 */
final class McpToolLabels {

    record Label(String name, String title, String group, String summary) {
    }

    /** Na ordem em que aparecem na tela. */
    static final List<Label> ALL = List.of(
            label("search_contacts", "Buscar contatos", "Contatos",
                    "Encontra pacientes e contatos por nome, e-mail ou telefone."),
            label("get_contact", "Ver contato", "Contatos",
                    "Mostra os dados de um contato."),
            label("get_customer", "Ver cliente", "Contatos",
                    "Mostra os dados de um cliente."),
            label("get_customer_360", "Ver resumo completo do cliente", "Contatos",
                    "Dados, oportunidades, tarefas, histórico e próxima ação."),
            label("search_appointments", "Buscar consultas", "Agenda",
                    "Lista as consultas por data ou por paciente."),
            label("search_appointment_types", "Listar tipos de consulta", "Agenda",
                    "Tipos ativos, com duração e responsáveis."),
            label("search_professionals", "Listar profissionais", "Agenda",
                    "Profissionais da clínica que atendem consultas."),
            label("search_opportunities", "Buscar oportunidades", "Negócios",
                    "Oportunidades por situação, etapa, responsável ou contato."),
            label("get_opportunity", "Ver oportunidade", "Negócios",
                    "Mostra os dados de uma oportunidade."),
            label("get_pipeline", "Ver funil de vendas", "Negócios",
                    "Mostra um funil e as suas etapas."),
            label("list_stale_deals", "Ver negócios parados", "Negócios",
                    "Negócios na mesma etapa além do prazo do funil."),
            label("search_activities", "Buscar atividades", "Negócios",
                    "Ligações, reuniões e outros registros de contato."),
            label("get_activity", "Ver atividade", "Negócios",
                    "Mostra os dados de uma atividade."),
            label("search_tasks", "Buscar tarefas", "Tarefas",
                    "Lista as tarefas, com filtro por situação."),
            label("get_task", "Ver tarefa", "Tarefas",
                    "Mostra os dados de uma tarefa."),
            label("summarize_team_tasks", "Contar tarefas da equipe", "Tarefas",
                    "Abertas, atrasadas e priorizadas por pessoa."),
            label("list_open_tasks", "Listar tarefas abertas", "Tarefas",
                    "Responsável, cliente, criação e dias de atraso."),
            label("list_waiting_customers", "Clientes esperando resposta", "Atendimento",
                    "Conversas abertas esperando a equipe, da mais antiga para a mais nova."),
            label("finance_summary", "Resumo financeiro", "Financeiro",
                    "Receitas, despesas, valores em aberto e saldo do período."),
            label("search_transactions", "Buscar lançamentos financeiros", "Financeiro",
                    "Receitas e despesas por período, situação e categoria."),
            label("search_catalog", "Buscar procedimentos e exames", "Catálogo e estoque",
                    "Serviços do catálogo, com categoria e preço."),
            label("search_stock", "Consultar estoque", "Catálogo e estoque",
                    "Produtos com saldo, estoque mínimo e itens em falta."));

    private McpToolLabels() {
    }

    /** Ferramenta nova sem rótulo aparece com o nome técnico, no fim da lista. */
    static Label of(String name, String description) {
        return ALL.stream().filter(l -> l.name().equals(name)).findFirst()
                .orElseGet(() -> new Label(name, name, "Outras", description));
    }

    static int order(String name) {
        for (int i = 0; i < ALL.size(); i++) {
            if (ALL.get(i).name().equals(name)) {
                return i;
            }
        }
        return ALL.size();
    }

    private static Label label(String name, String title, String group, String summary) {
        return new Label(name, title, group, summary);
    }
}
