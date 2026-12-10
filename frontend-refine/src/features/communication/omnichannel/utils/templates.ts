import type { ApprovedTemplate, TemplateChoice } from "../types/omnichannel.types";

/** Como o cliente vai ver a mensagem; campo vazio continua aparecendo como {{1}}. */
export function previewTemplate(template: ApprovedTemplate, values: string[]): string {
  return template.body.replace(/\{\{\s*(\w+)\s*\}\}/g, (field, name: string) => {
    return values[template.variables.indexOf(name)]?.trim() || field;
  });
}

export function isChoiceReady(
  templates: ApprovedTemplate[],
  choice: TemplateChoice | null,
): choice is TemplateChoice {
  const template = templates.find((item) => item.id === choice?.templateId);
  return !!template && template.variables.every((_, i) => !!choice?.values[i]?.trim());
}

/** Lê o ID da conta do WhatsApp guardado na configuração do canal. */
export function readWabaId(config: string | null | undefined): string {
  try {
    const value = JSON.parse(config || "{}").wabaId;
    return value === undefined || value === null ? "" : String(value);
  } catch {
    return "";
  }
}

/** Guarda o ID sem perder o resto da configuração. Se ela não for um JSON, fica como está. */
export function writeWabaId(config: string | undefined, wabaId: string): string | undefined {
  if (readWabaId(config) === wabaId.trim()) return config;
  try {
    const parsed = JSON.parse(config || "{}");
    if (wabaId.trim()) parsed.wabaId = wabaId.trim();
    else delete parsed.wabaId;
    return JSON.stringify(parsed);
  } catch {
    return config;
  }
}
