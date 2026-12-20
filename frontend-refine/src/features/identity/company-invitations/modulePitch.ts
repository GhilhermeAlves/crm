import type { CompanyModuleName } from "@/features/identity/modules/types/modules.types";

/**
 * Vitrine do convite: o que cada módulo não assinado entrega para a empresa. O convidado só lê e
 * pode pedir a inclusão a quem enviou o convite; nada é ativado pela tela.
 */
export const MODULE_PITCH: Partial<Record<CompanyModuleName, string>> = {
  CRM: "Organize os contatos que chegam e acompanhe cada conversa até virar cliente, sem perder nenhum retorno.",
  SALES:
    "Veja todas as negociações num funil, saiba o que está perto de fechar e registre pedidos e vendas.",
  PATIENTS:
    "Ficha completa de cada paciente: anamnese, evolução, procedimentos, documentos e histórico num só lugar.",
  AGENDA:
    "Agenda online com horários, salas e bloqueios. Menos faltas com lembretes e retornos programados.",
  FINANCE:
    "Contas a pagar e a receber, fluxo de caixa, taxa de cartão e simulador de crédito para fechar mais vendas.",
  TASKS: "Distribua tarefas para a equipe e acompanhe o que está pendente, atrasado e concluído.",
  ASSISTANT: "Um assistente que responde dúvidas sobre o sistema e ajuda a equipe no dia a dia.",
  INBOX:
    "Todas as conversas de WhatsApp, Instagram e e-mail numa caixa só, com fila, transferência e histórico.",
  CHANNELS:
    "Conecte o WhatsApp e outros canais da empresa para atender e enviar mensagens direto pelo CRM.",
  FOLLOW_UPS: "Mensagens de acompanhamento automáticas para não deixar nenhum contato esfriar.",
  CAMPAIGNS: "Envie campanhas para grupos de contatos e acompanhe quem recebeu e respondeu.",
  WORKFLOWS:
    "Automatize tarefas repetitivas: quando algo acontece, o sistema faz o próximo passo sozinho.",
  CATALOG: "Cadastre serviços e produtos com preço, para orçar e vender com rapidez e sem erro.",
  INVENTORY: "Controle a entrada e a saída de materiais e saiba quando é hora de repor.",
  REPORTS: "Relatórios prontos de vendas, atendimento e financeiro para decidir com números.",
  STORAGE:
    "Guarde arquivos e modelos de documentos da empresa com segurança, organizados por pessoa.",
  AGENDA_SETTINGS:
    "Ajuste horários de atendimento, tipos de consulta e regras da agenda da sua equipe.",
  AI_AGENT:
    "Agente de IA que atende no WhatsApp 24 horas, responde dúvidas com a sua base de conhecimento e agenda.",
  DOCUMENTS:
    "Modelos de contratos, receitas e termos preenchidos automaticamente e assinados digitalmente.",
  DATA_MIGRATION:
    "Traga seus contatos e cadastros de outro sistema ou planilha sem digitar tudo de novo.",
  ROLES: "Defina o que cada pessoa da equipe pode ver e fazer no sistema.",
  AUDIT: "Saiba quem fez cada alteração e quando, para mais segurança e controle.",
  CREDIT_SIMULATOR:
    "Simule parcelas e taxas na hora para apresentar a melhor condição de pagamento.",
  PATIENT_BILLING:
    "Cobre por boleto e Pix direto do sistema, com baixa automática quando o cliente paga.",
  WHATSAPP: "Conecte o WhatsApp da empresa por QR code e atenda pelo CRM.",
  PEOPLE: "Cadastro único de pessoas e clientes, com documentos, endereços e histórico.",
  SUPPLIERS: "Cadastre fornecedores e laboratórios e ligue as compras ao financeiro e ao estoque.",
  EMPLOYEES: "Cadastro da equipe com cargos, especialidades e registro profissional.",
  LOCATIONS: "Cadastre unidades, salas e locais de atendimento.",
};

/** Valor do módulo na vitrine: preço cadastrado pelo dono do CRM ou "Sob consulta". */
export function modulePriceLabel(prices: Record<string, number | null>, module: string): string {
  const cents = prices[module];
  if (cents === undefined || cents === null) return "Sob consulta";
  return `${(cents / 100).toLocaleString("pt-BR", { style: "currency", currency: "BRL" })}/mês`;
}
