"use client";

import { usePresence } from "../hooks/useMonitor";
import { useOmnichannelPermissions } from "../hooks/useOmnichannel";

/** Em qualquer tela do CRM, quem atende conta como conectado no painel ao vivo. */
export function PresenceSignal() {
  const { canSend, canTakeover, canUpdate } = useOmnichannelPermissions();
  usePresence(canSend || canTakeover || canUpdate);
  return null;
}
