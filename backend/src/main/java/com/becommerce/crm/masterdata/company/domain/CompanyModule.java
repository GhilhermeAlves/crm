package com.becommerce.crm.masterdata.company.domain;

/**
 * Módulos que o SUPER_ADMIN liga/desliga por empresa (V104). Pacientes não
 * depende de CRM: uma clínica pode desligar o comercial e manter a ficha.
 */
public enum CompanyModule {
    /** Comercial: leads e histórico de interações. */
    CRM,
    /** Vendas: pipeline (funil e oportunidades), central de vendas e pedidos (V214). */
    SALES,
    /** Lista e ficha de pacientes (área da saúde). */
    PATIENTS,
    /** Agenda, tipos de consulta, cadeiras, bloqueios, retornos e feriados. */
    AGENDA,
    /** Financeiro. */
    FINANCE,
    /** Tarefas. */
    TASKS,
    /** Léo: assistente de IA da conta (menu Atendimento). */
    ASSISTANT,
    /** Conversas, chat interno e painel ao vivo (menu Atendimento). */
    INBOX,
    /** Canais do atendimento (menu Conexões, V214). Só controla o menu: a API de canais é do Inbox. */
    CHANNELS,
    /** Follow-ups. */
    FOLLOW_UPS,
    /** Campanhas. */
    CAMPAIGNS,
    /** Automações. */
    WORKFLOWS,
    /** Catálogo. */
    CATALOG,
    /** Estoque. */
    INVENTORY,
    /** Relatórios. */
    REPORTS,
    /** Arquivos. */
    STORAGE,
    /** Configurações da agenda (ajustes, disponibilidade, cadeiras, feriados...). */
    AGENDA_SETTINGS,
    /**
     * Antigo módulo da conta de e-mail. Não é mais opcional nem bloqueia rotas: a conta de envio
     * é o canal de e-mail. Fica no enum porque empresas antigas têm o valor gravado.
     */
    EMAIL_SETTINGS,
    /** Configuração do agente de IA do atendimento. */
    AI_AGENT,
    /** Modelos de documentos, anamnese e receituários. */
    DOCUMENTS,
    /** Migração de dados (importação). */
    DATA_MIGRATION,
    /** Perfis e permissões. */
    ROLES,
    /** Auditoria. */
    AUDIT,
    /** Simulador de crédito e taxas do cartão, na mesma tela do Financeiro (V214). */
    CREDIT_SIMULATOR,
    /**
     * Antigo módulo das taxas do cartão, unido ao {@link #CREDIT_SIMULATOR} (V214). Fica no enum
     * porque empresas antigas têm o valor gravado.
     */
    CARD_FEES,
    /** Cobrança de pacientes pelo Asaas (boleto/Pix). */
    PATIENT_BILLING,
    /** Conexão do WhatsApp (Configurações). */
    WHATSAPP,
    /** Telegram do assistente Léo (Configurações). */
    TELEGRAM,
    /** Cadastro geral de pessoas e, fora da saúde, Clientes. Pacientes tem módulo próprio. */
    PEOPLE,
    /** Pessoas → Fornecedores. */
    SUPPLIERS,
    /** Pessoas → Funcionários (profissionais, cargos e especialidades). */
    EMPLOYEES,
    /** Pessoas → Localidades (país, estado, cidade e bairro). */
    LOCATIONS,
    /** Exame tricológico, IA na tricoscopia e relatório: ligado pelo segmento TRICHOLOGY, não é opcional. */
    TRICHOLOGY
}
