import { useEffect } from "react";

/** Imagem que não carrega não pode travar a impressão. */
const MAX_WAIT_MS = 5_000;

/** Espera as imagens do documento (logo, fotos): sem isso elas saem em branco no papel. */
export async function waitForImages(doc: Document): Promise<void> {
  const images = Array.from(doc.images).map((image) =>
    // decode() rejeita imagem quebrada; nesse caso imprime sem ela.
    typeof image.decode === "function" ? image.decode().catch(() => undefined) : undefined,
  );
  if (images.length === 0) return;
  await Promise.race([
    Promise.all(images),
    new Promise((resolve) => setTimeout(resolve, MAX_WAIT_MS)),
  ]);
}

/** Abre a impressão quando os dados estiverem na tela e as imagens carregadas. */
export function usePrintWhenReady(ready: boolean) {
  useEffect(() => {
    if (!ready) return;
    let cancelled = false;
    void waitForImages(document).then(() => {
      if (!cancelled) window.print();
    });
    return () => {
      cancelled = true;
    };
  }, [ready]);
}
