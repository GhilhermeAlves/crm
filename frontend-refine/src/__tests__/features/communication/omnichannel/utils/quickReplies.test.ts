import { describe, expect, it } from "vitest";
import {
  fillVariables,
  matchQuickReplies,
} from "@/features/communication/omnichannel/utils/quickReplies";

const replies = [
  { id: "1", shortcut: "endereço", body: "Rua A" },
  { id: "2", shortcut: "pix", body: "Chave e endereço" },
];
const ids = (input: string) => matchQuickReplies(input, replies)?.map((r) => r.id);

describe("atalhos de mensagem", () => {
  it("troca as variáveis e some com o nome ausente", () => {
    const body = "Olá {{nome}}, seu número é {{ telefone }}.";
    expect(fillVariables(body, { name: "Maria Souza", phone: "+55" })).toBe(
      "Olá Maria, seu número é +55.",
    );
    expect(fillVariables(body, { name: " ", phone: "+55" })).toBe("Olá, seu número é +55.");
    // "$&" no nome não pode virar comando de substituição.
    expect(fillVariables("{{nome}}", { name: "$&", phone: "" })).toBe("$&");
  });

  it("procura só com a barra no início e sem espaço", () => {
    expect(ids("/")).toEqual(["1", "2"]);
    expect(ids("/endereco")).toEqual(["1", "2"]);
    expect(ids("/PI")).toEqual(["2"]);
    expect(ids("/nada")).toEqual([]);
    expect(matchQuickReplies("oi /pix", replies)).toBeNull();
    expect(matchQuickReplies("/pix agora", replies)).toBeNull();
  });
});
