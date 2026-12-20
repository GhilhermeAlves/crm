"use client";

import { Mail } from "lucide-react";

export type EmailSample = { contactName: string; subject: string; body: string };

/** Amostras escritas pelo agente antes de disparar: assunto, para quem e o texto. */
export function EmailSamples({ samples }: { samples: EmailSample[] }) {
  return (
    <ul className="space-y-3">
      {samples.map((s, i) => (
        <li key={i} className="rounded-lg border p-3">
          <p className="flex items-center gap-2 text-xs text-muted-foreground">
            <Mail className="h-3.5 w-3.5" /> Para {s.contactName}
          </p>
          <p className="mt-1 font-medium">{s.subject}</p>
          <p className="mt-2 whitespace-pre-line text-sm">{s.body}</p>
        </li>
      ))}
    </ul>
  );
}
