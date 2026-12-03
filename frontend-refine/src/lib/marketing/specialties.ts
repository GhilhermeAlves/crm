/**
 * Páginas públicas por especialidade (SEO). Cada página descreve só recursos
 * que o CRM já oferece; não prometer funcionalidade inexistente.
 */
export type Specialty = {
  slug: string;
  name: string;
  title: string;
  description: string;
  keywords: string[];
  headline: string;
  intro: string;
  features: { title: string; text: string }[];
  faq: { q: string; a: string }[];
};

export const SPECIALTIES: Specialty[] = [
  {
    slug: "tricologia",
    name: "Tricologia",
    title: "CRM para clínicas de tricologia — tricoscopia, laudos e agenda",
    description:
      "Sistema para tricologistas: tricoscopia, laudo de tricologia em PDF com verificação, anamnese por link, agenda e atendimento no WhatsApp com IA.",
    keywords: [
      "software para tricologia",
      "sistema para tricologista",
      "CRM tricologia",
      "laudo de tricologia",
      "tricoscopia",
      "prontuário tricologia",
    ],
    headline: "O CRM feito para quem cuida de cabelo e couro cabeludo",
    intro:
      "Do primeiro contato no WhatsApp ao laudo de tricologia: acompanhe cada paciente com tricoscopia, evolução do tratamento e relatórios prontos para entregar.",
    features: [
      {
        title: "Módulo de tricologia",
        text: "Avaliação tricológica estruturada e registro de tricoscopia por região do couro cabeludo.",
      },
      {
        title: "Laudo em PDF com verificação",
        text: "Gere o relatório do paciente em PDF com código que qualquer pessoa pode conferir online.",
      },
      {
        title: "Leitura de exames com IA",
        text: "Envie imagens de exames e deixe a IA extrair os valores para o prontuário.",
      },
      {
        title: "Evolução do tratamento",
        text: "Registre cada sessão e acompanhe a resposta do paciente ao longo do protocolo.",
      },
      {
        title: "Anamnese por link",
        text: "O paciente preenche o cadastro e a anamnese pelo celular, com assinatura, antes da consulta.",
      },
      {
        title: "Agenda e WhatsApp com IA",
        text: "Um agente de IA responde, tira dúvidas e marca horários direto na agenda do profissional.",
      },
    ],
    faq: [
      {
        q: "O sistema serve para tricologista que atende sozinho?",
        a: "Sim. O plano Essencial é pensado para o profissional que atende sozinho e pode crescer com a clínica.",
      },
      {
        q: "O paciente consegue conferir o laudo?",
        a: "Sim. Cada relatório tem um código de verificação que pode ser consultado em uma página pública.",
      },
      {
        q: "Consigo importar meus pacientes de outra planilha?",
        a: "Sim. Há importação de pacientes e de procedimentos a partir de planilhas.",
      },
    ],
  },
  {
    slug: "odontologia",
    name: "Odontologia",
    title: "CRM para clínicas odontológicas — agenda, orçamentos e WhatsApp com IA",
    description:
      "Sistema para dentistas: agenda por profissional, orçamentos de tratamento, cobrança por Pix, anamnese por link e atendimento no WhatsApp com IA.",
    keywords: [
      "software para dentista",
      "sistema para clínica odontológica",
      "CRM odontologia",
      "agenda odontológica",
      "orçamento odontológico",
      "anamnese odontológica",
    ],
    headline: "Mais pacientes na cadeira, menos tempo no WhatsApp",
    intro:
      "Centralize conversas, agenda, orçamentos e financeiro da clínica odontológica. A IA atende e agenda; sua equipe foca no tratamento.",
    features: [
      {
        title: "Agenda por profissional",
        text: "Cada dentista com sua agenda, horários e confirmação de consultas em um só lugar.",
      },
      {
        title: "Orçamentos de tratamento",
        text: "Monte orçamentos com os procedimentos da clínica e acompanhe quais foram aprovados.",
      },
      {
        title: "Simulador de crédito e cobrança por Pix",
        text: "Mostre as condições de pagamento ao paciente e envie a cobrança sem sair do sistema.",
      },
      {
        title: "Funil de vendas",
        text: "Acompanhe cada avaliação até o fechamento do tratamento, sem perder oportunidades.",
      },
      {
        title: "Anamnese e documentos",
        text: "Anamnese por link com assinatura e documentos do paciente guardados no prontuário.",
      },
      {
        title: "WhatsApp com agente de IA",
        text: "Respostas imediatas, dúvidas frequentes e agendamento automático a qualquer hora.",
      },
    ],
    faq: [
      {
        q: "Funciona para clínicas com vários dentistas?",
        a: "Sim. A equipe tem papéis e permissões, e cada profissional tem sua própria agenda.",
      },
      {
        q: "Posso cobrar o paciente pelo sistema?",
        a: "Sim. É possível gerar cobranças por Pix e acompanhar os pagamentos no financeiro.",
      },
      {
        q: "Os dados da clínica ficam seguros?",
        a: "Sim. Os dados são isolados por empresa e o acesso é controlado por usuário.",
      },
    ],
  },
  {
    slug: "estetica",
    name: "Estética",
    title: "CRM para clínicas de estética — agenda, pacotes e WhatsApp com IA",
    description:
      "Sistema para clínicas de estética: agenda, evolução de sessões, orçamentos, cobrança por Pix, anamnese por link e atendimento no WhatsApp com IA.",
    keywords: [
      "software para clínica de estética",
      "sistema para estética",
      "CRM estética",
      "agenda para esteticista",
      "ficha de anamnese estética",
      "gestão de clínica de estética",
    ],
    headline: "Sua clínica de estética organizada do primeiro contato ao retorno",
    intro:
      "Transforme conversas do Instagram e WhatsApp em agendamentos, acompanhe cada sessão e venda mais procedimentos com um funil claro.",
    features: [
      {
        title: "WhatsApp com agente de IA",
        text: "A IA responde dúvidas sobre procedimentos e marca horários enquanto você atende.",
      },
      {
        title: "Agenda e confirmações",
        text: "Agenda por profissional e sala de atendimento, com visão do dia e da semana.",
      },
      {
        title: "Evolução das sessões",
        text: "Registre cada sessão, com observações e imagens, no prontuário do paciente.",
      },
      {
        title: "Orçamentos e funil de vendas",
        text: "Monte propostas com seus procedimentos e acompanhe quem fechou e quem precisa de retorno.",
      },
      {
        title: "Anamnese por link",
        text: "Ficha de anamnese preenchida e assinada pelo cliente antes do procedimento.",
      },
      {
        title: "Financeiro e relatórios",
        text: "Cobrança por Pix, controle financeiro e relatórios de faturamento e atendimentos.",
      },
    ],
    faq: [
      {
        q: "Serve para esteticista autônoma?",
        a: "Sim. Há plano para quem atende sozinha e planos maiores para clínicas com equipe.",
      },
      {
        q: "A IA responde no meu WhatsApp?",
        a: "Sim. Você conecta o WhatsApp da clínica e o agente atende com as informações que você cadastrar.",
      },
      {
        q: "Posso usar no celular?",
        a: "Sim. O sistema funciona no navegador do celular e pode ser instalado como aplicativo.",
      },
    ],
  },
];

export const findSpecialty = (slug: string) => SPECIALTIES.find((s) => s.slug === slug);
