"use client";

import { Suspense, useState } from "react";
import { useSearchParams } from "next/navigation";
import { Button } from "@/components/ui/button";

type State = "ask" | "loading" | "done" | "invalid";

/**
 * Link "não quero mais receber" dos e-mails. Só descadastra no clique: leitores de e-mail e
 * antivírus abrem os links sozinhos, e isso não pode tirar ninguém da lista.
 */
function UnsubscribeContent() {
  const token = useSearchParams().get("t");
  const [state, setState] = useState<State>(token ? "ask" : "invalid");

  const confirm = () => {
    if (!token) return;
    setState("loading");
    fetch("/api/v1/public/email/unsubscribe", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ token }),
    })
      .then((r) => setState(r.ok ? "done" : "invalid"))
      .catch(() => setState("invalid"));
  };

  return (
    <main className="mx-auto flex min-h-screen max-w-md flex-col justify-center gap-3 p-6 text-center">
      {(state === "ask" || state === "loading") && (
        <>
          <h1 className="text-xl font-semibold">Não quer mais receber nossos e-mails?</h1>
          <Button onClick={confirm} disabled={state === "loading"} className="mx-auto">
            {state === "loading" ? "Confirmando…" : "Confirmar descadastro"}
          </Button>
        </>
      )}
      {state === "done" && (
        <>
          <h1 className="text-xl font-semibold">Pronto</h1>
          <p>Você não vai mais receber nossos e-mails.</p>
        </>
      )}
      {state === "invalid" && (
        <>
          <h1 className="text-xl font-semibold">Não deu certo</h1>
          <p>Este link não é válido. Responda o e-mail pedindo para sair da lista.</p>
        </>
      )}
    </main>
  );
}

export default function UnsubscribePage() {
  return (
    <Suspense>
      <UnsubscribeContent />
    </Suspense>
  );
}
