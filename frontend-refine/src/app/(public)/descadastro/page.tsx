"use client";

import { Suspense, useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";

type State = "loading" | "done" | "invalid";

/** Link "não quero mais receber" dos e-mails: chama a rota pública e confirma. */
function UnsubscribeContent() {
  const token = useSearchParams().get("t");
  const [state, setState] = useState<State>("loading");

  useEffect(() => {
    if (!token) {
      setState("invalid");
      return;
    }
    fetch("/api/v1/public/email/unsubscribe", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ token }),
    })
      .then((r) => setState(r.ok ? "done" : "invalid"))
      .catch(() => setState("invalid"));
  }, [token]);

  return (
    <main className="mx-auto flex min-h-screen max-w-md flex-col justify-center gap-3 p-6 text-center">
      {state === "loading" && <p className="text-muted-foreground">Confirmando…</p>}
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
