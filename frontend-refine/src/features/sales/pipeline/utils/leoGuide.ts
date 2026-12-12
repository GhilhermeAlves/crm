/** Modelo para começar: uma seção geral e uma por etapa do pipeline. */
export function guideTemplate(stages: string[]): string {
  return [
    "# Como vendemos",
    "Quem é o cliente, o que oferecemos e o tom das mensagens.",
    "",
    ...stages.flatMap((stage) => [
      `## ${stage}`,
      "- O que precisa acontecer nesta etapa:",
      "- Quando o negócio pode avançar:",
      "- O que dizer ao cliente:",
      "",
    ]),
    "# Objeções comuns",
    "- O cliente diz: … / Responder: …",
  ].join("\n");
}
