"use client";

import Link from "next/link";
import { Ban } from "lucide-react";
import { Card, CardContent } from "@/components/ui/card";
import { Switch } from "@/components/ui/switch";
import { ROUTES } from "@/lib/constants";
import { useAppCategories } from "../../hooks/useAgents";
import type { DraftProps } from "./draft";

/** Aba Apps conectados: categorias que o agente usa e o que ele nunca faz em cada uma. */
export function AppsTab({ draft, onSettings }: DraftProps) {
  const { data = [] } = useAppCategories();
  const selected = draft.settings.connectedAppCategories;

  const toggle = (code: string, on: boolean) =>
    onSettings({
      connectedAppCategories: on ? [...selected, code] : selected.filter((c) => c !== code),
    });

  return (
    <div className="space-y-3">
      <p className="text-sm text-muted-foreground">
        Ative as categorias de apps que este agente pode usar. Os bloqueios valem sempre, mesmo com
        acesso.
      </p>
      <div className="grid gap-3 md:grid-cols-2">
        {data.map((cat) => {
          const on = selected.includes(cat.code);
          return (
            <Card key={cat.code} className={on ? "border-primary" : undefined}>
              <CardContent className="space-y-3 p-4">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="font-semibold">{cat.label}</p>
                    <p className="text-xs text-muted-foreground">{cat.description}</p>
                  </div>
                  <Switch
                    aria-label={`Usar ${cat.label}`}
                    checked={on}
                    onCheckedChange={(v) => toggle(cat.code, v)}
                  />
                </div>
                <div>
                  <p className="text-xs font-medium">Nunca faz, mesmo com acesso</p>
                  <ul className="mt-1 space-y-0.5">
                    {cat.neverDo.map((rule) => (
                      <li key={rule} className="flex gap-1.5 text-xs text-muted-foreground">
                        <Ban className="mt-0.5 h-3 w-3 shrink-0 text-destructive" />
                        {rule}
                      </li>
                    ))}
                  </ul>
                </div>
                <Link
                  href={ROUTES.APPS}
                  className="text-xs font-medium text-primary hover:underline"
                >
                  Conectar
                </Link>
              </CardContent>
            </Card>
          );
        })}
      </div>
    </div>
  );
}
