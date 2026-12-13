import { describe, expect, it } from "vitest";
import { channelAttention } from "@/features/connections/utils/channelAttention";
import type { Channel } from "@/features/communication/omnichannel/types/omnichannel.types";

const base: Channel = {
  id: "1",
  companyId: "c",
  type: "WHATSAPP",
  provider: "META_CLOUD",
  name: "Atendimento",
  status: "ACTIVE",
  externalId: "123",
  config: null,
  secretsRef: null,
  encryptedCredentials: true,
  createdAt: "",
  updatedAt: "",
};

describe("channelAttention", () => {
  it("canal Meta com token cifrado está ok", () => {
    expect(channelAttention(base)).toBeNull();
  });

  it("canal Meta ainda no token do servidor precisa de atenção", () => {
    expect(channelAttention({ ...base, encryptedCredentials: false })).toContain("token");
  });

  it("erro de conexão vem antes do token", () => {
    expect(channelAttention({ ...base, status: "ERROR", encryptedCredentials: false })).toContain(
      "erro",
    );
  });

  it("QR code (Evolution) não pede token", () => {
    expect(
      channelAttention({ ...base, provider: "EVOLUTION", encryptedCredentials: false }),
    ).toBeNull();
  });
});
