import { ROUTES } from "@/lib/constants";

export type TourStep = {
  id: string;
  title: string;
  text: string;
  /** Endereço do item do menu destacado; sem ele o balão aparece no centro. */
  target?: string;
  /** Atalho opcional para abrir a tela agora (o tour continua aberto). */
  action?: { label: string; href: string };
};

/**
 * Etapas do tour de boas-vindas (decisão de 2026-12-19). Com o módulo de Canais, começa pela
 * conexão do WhatsApp; sem ele, vai direto ao cadastro de pessoa e ao atendimento.
 */
export function buildTourSteps(hasChannels: boolean): TourStep[] {
  const steps: TourStep[] = [
    {
      id: "welcome",
      title: "Boas-vindas ao CRM!",
      text: "Em poucos passos você vê como começar: conectar seus canais, cadastrar pessoas e atender. Leva menos de um minuto.",
    },
  ];
  if (hasChannels) {
    steps.push({
      id: "whatsapp",
      title: "1. Conecte o WhatsApp",
      text: "Em Canais você conecta o WhatsApp da empresa lendo um QR code. Assim as mensagens chegam direto no CRM.",
      target: ROUTES.CHANNELS,
      action: { label: "Abrir Canais", href: ROUTES.CHANNELS },
    });
  }
  const offset = hasChannels ? 1 : 0;
  steps.push(
    {
      id: "person",
      title: `${1 + offset}. Cadastre uma pessoa`,
      text: "Em Pessoas você cadastra clientes e contatos com telefone, e-mail e documentos. Tudo o que acontece com ela fica no histórico.",
      target: ROUTES.PEOPLE,
      action: { label: "Nova pessoa", href: `${ROUTES.PEOPLE}/new` },
    },
    {
      id: "inbox",
      title: `${2 + offset}. Inicie um atendimento`,
      text: "No Atendimento você conversa com a pessoa, transfere para a equipe e acompanha a fila. Use o botão de nova conversa para começar.",
      target: ROUTES.INBOX,
      action: { label: "Abrir Atendimento", href: ROUTES.INBOX },
    },
    {
      id: "done",
      title: "Tudo pronto!",
      text: "Você pode rever este tour quando quiser pedindo ajuda à equipe de suporte. Bom trabalho!",
    },
  );
  return steps;
}
