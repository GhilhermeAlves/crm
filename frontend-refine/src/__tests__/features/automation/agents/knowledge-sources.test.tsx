import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";
import { KnowledgeSources } from "@/features/automation/agents/components/detail/KnowledgeSources";

describe("KnowledgeSources", () => {
  it("mostra quantos trechos da base a resposta usou, com título e texto", () => {
    render(
      <KnowledgeSources
        sources={[
          { title: "Tabela de preços › Pagamento", content: "Aceitamos Pix e cartão." },
          { title: "Horários", content: "Segunda a sexta, das 8h às 18h." },
        ]}
      />,
    );

    expect(screen.getByText("Base consultada: 2 trechos")).toBeTruthy();
    expect(screen.getByText("Tabela de preços › Pagamento")).toBeTruthy();
    expect(screen.getByText("Aceitamos Pix e cartão.")).toBeTruthy();
  });

  it("avisa quando a base não tinha nada sobre a pergunta", () => {
    render(<KnowledgeSources sources={[]} />);

    expect(screen.getByText("Nenhum trecho da base de conhecimento foi usado.")).toBeTruthy();
  });
});
