import { ChevronRight } from "lucide-react";

/** "Como contamos": regra de cada número, fechada por padrão. */
export function HowWeCount({ items }: { items: { title?: string; text: string }[] }) {
  if (items.length === 0) return null;
  return (
    <details className="group w-full text-xs text-muted-foreground">
      <summary className="inline-flex cursor-pointer list-none items-center gap-1 font-medium hover:text-foreground">
        <ChevronRight className="h-3.5 w-3.5 transition-transform group-open:rotate-90" />
        Como contamos
      </summary>
      <div className="mt-2 w-full space-y-2 rounded-md border bg-background p-3">
        {items.map((item) => (
          <p key={item.text}>
            {item.title && <span className="font-semibold text-foreground">{item.title}: </span>}
            {item.text}
          </p>
        ))}
      </div>
    </details>
  );
}
