import { describe, it, expect } from "vitest";
import { t } from "@/i18n";
import texts from "@/i18n/pt-BR.json";

describe("textos da interface", () => {
  it("devolve o texto da chave", () => {
    expect(t("inbox.tab.mine")).toBe(texts["inbox.tab.mine"]);
  });

  it("troca os marcadores pelos parâmetros", () => {
    expect(t("find.position", { n: 1, total: 2 })).toBe("1 de 2");
    expect(t("inbox.summary.mine", { n: 0 })).toBe("0 suas");
  });

  it("não interpreta o conteúdo do parâmetro", () => {
    expect(t("inbox.empty.searchText", { tab: "{query}", query: "$& {tab}" })).toBe(
      'Nada em {query} para "$& {tab}".',
    );
  });

  it("mantém o marcador quando falta o parâmetro", () => {
    expect(t("inbox.waiting")).toBe("Aguardando há {time}");
  });

  it("não tem texto vazio", () => {
    expect(Object.entries(texts).filter(([, text]) => !text.trim())).toEqual([]);
  });
});
