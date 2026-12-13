import type { Channel } from "@/features/communication/omnichannel/types/omnichannel.types";

/** Motivo para o canal aparecer em "Precisa de atenção"; null quando está tudo certo. */
export function channelAttention(channel: Channel): string | null {
  if (channel.status === "ERROR") return "O canal está com erro de conexão.";
  if (
    (channel.provider === "META_CLOUD" || channel.provider === "META_INSTAGRAM") &&
    !channel.encryptedCredentials
  ) {
    return "Usa o token do servidor. Cadastre o token deste canal.";
  }
  if (channel.status === "INACTIVE") return "Canal desativado.";
  return null;
}
