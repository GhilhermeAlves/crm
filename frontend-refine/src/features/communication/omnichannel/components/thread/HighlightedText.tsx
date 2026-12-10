/** Texto com o termo pesquisado destacado (sem diferenciar maiúsculas). */
export function HighlightedText({ text, term }: { text: string; term: string }) {
  if (!term) return <>{text}</>;
  const escaped = term.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  // Com grupo de captura, os índices ímpares são os trechos encontrados.
  return (
    <>
      {text.split(new RegExp(`(${escaped})`, "gi")).map((part, i) =>
        i % 2 === 1 ? (
          <mark key={i} className="rounded-sm bg-yellow-300 text-black">
            {part}
          </mark>
        ) : (
          part
        ),
      )}
    </>
  );
}
