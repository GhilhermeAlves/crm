import { describe, it, expect } from "vitest";
import { modelChoices } from "@/features/automation/ai/hooks/useAiModels";

describe("modelChoices", () => {
  it("usa os modelos que a chave acessa", () => {
    expect(modelChoices(["gpt-4o-mini", "gpt-4o"], "gpt-4o")).toEqual(["gpt-4o-mini", "gpt-4o"]);
  });

  it("sem resposta da chave, mostra a lista suportada", () => {
    expect(modelChoices(undefined, null)).toEqual([
      "gpt-4o-mini",
      "gpt-4.1-mini",
      "gpt-4o",
      "gpt-4.1",
    ]);
  });

  it("mantém visível o modelo atual fora da lista", () => {
    expect(modelChoices(["gpt-4o-mini"], "gpt-3.5-turbo")).toEqual([
      "gpt-3.5-turbo",
      "gpt-4o-mini",
    ]);
  });
});
