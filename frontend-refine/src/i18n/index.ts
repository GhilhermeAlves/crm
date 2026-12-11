import texts from "./pt-BR.json";

/** Chaves do pt-BR.json; uma chave inexistente falha na checagem de tipos. */
export type TextKey = keyof typeof texts;

type TextParams = Record<string, string | number>;

/**
 * Texto da interface pela chave. Para renomear algo na tela, mude só o valor em
 * pt-BR.json. Marcadores como {name} são trocados pelos parâmetros.
 */
export function t(key: TextKey, params: TextParams = {}): string {
  return texts[key].replace(/\{(\w+)\}/g, (marker, name: string) =>
    Object.hasOwn(params, name) ? String(params[name]) : marker,
  );
}
