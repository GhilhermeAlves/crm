package com.becommerce.crm.masterdata.company.domain;

/**
 * Módulos que o SUPER_ADMIN liga/desliga por empresa (V104). Pacientes não
 * depende de CRM: uma clínica pode desligar o comercial e manter a ficha.
 */
public enum CompanyModule {
    /** Comercial: contatos, funil, oportunidades, leads. */
    CRM,
    /** Lista e ficha de pacientes (área da saúde). */
    PATIENTS,
    /** Agenda, tipos de consulta, cadeiras, bloqueios, retornos e feriados. */
    AGENDA,
    /** Financeiro. */
    FINANCE,
    /** Tarefas. */
    TASKS,
    /** Léo · Assistente IA. */
    ASSISTANT,
    /** Inbox e Canais. */
    INBOX,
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
    /** Conta de e-mail da clínica. */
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
    /** Simulador de crédito (Financeiro). */
    CREDIT_SIMULATOR,
    /** Taxas do cartão (Financeiro). */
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
