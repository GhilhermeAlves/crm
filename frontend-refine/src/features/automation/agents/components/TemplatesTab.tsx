"use client";

import { useMemo, useState } from "react";
import { Search } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { useAgentTemplates } from "../hooks/useAgents";
import { CATEGORY_LABELS, type AgentCategory, type AgentTemplate } from "../types/agents.types";
import { AgentAvatar } from "./AgentAvatar";
import { TemplateDrawer } from "./TemplateDrawer";

const ALL = "ALL";

export function filterTemplates(
  templates: AgentTemplate[],
  category: string,
  integration: string,
  search: string,
): AgentTemplate[] {
  const term = search.trim().toLowerCase();
  return templates.filter(
    (t) =>
      (category === ALL || t.category === category) &&
      (integration === ALL || t.dependencies.some((d) => d.code === integration)) &&
      (!term || t.name.toLowerCase().includes(term) || t.description.toLowerCase().includes(term)),
  );
}

/** Aba "IAs prontas": filtros por categoria, integração e busca; cards com status. */
export function TemplatesTab({
  onUsed,
  initialIntegration = ALL,
}: {
  onUsed?: () => void;
  initialIntegration?: string;
}) {
  const { data = [], isLoading } = useAgentTemplates();
  const [category, setCategory] = useState<string>(ALL);
  const [integration, setIntegration] = useState<string>(initialIntegration);
  const [search, setSearch] = useState("");
  const [open, setOpen] = useState<AgentTemplate | null>(null);

  const integrations = useMemo(() => {
    const map = new Map<string, string>();
    data.forEach((t) => t.dependencies.forEach((d) => map.set(d.code, d.label)));
    return Array.from(map.entries());
  }, [data]);

  const visible = filterTemplates(data, category, integration, search);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-2">
        {[ALL, ...(Object.keys(CATEGORY_LABELS) as AgentCategory[])].map((c) => (
          <Button
            key={c}
            size="sm"
            variant={category === c ? "default" : "outline"}
            onClick={() => setCategory(c)}
          >
            {c === ALL ? "Todas" : CATEGORY_LABELS[c as AgentCategory]}
          </Button>
        ))}
        <Select value={integration} onValueChange={setIntegration}>
          <SelectTrigger className="h-9 w-52" aria-label="Filtrar por integração">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value={ALL}>Todas as integrações</SelectItem>
            {integrations.map(([code, label]) => (
              <SelectItem key={code} value={code}>
                {label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <div className="relative ml-auto w-full sm:w-64">
          <Search className="pointer-events-none absolute left-2.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Buscar IA pronta"
            aria-label="Buscar IA pronta"
            className="pl-8"
          />
        </div>
      </div>

      {isLoading ? (
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 6 }).map((_, i) => (
            <Skeleton key={i} className="h-36" />
          ))}
        </div>
      ) : visible.length === 0 ? (
        <p className="py-12 text-center text-sm text-muted-foreground">
          Nenhuma IA pronta com esses filtros.
        </p>
      ) : (
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-3">
          {visible.map((t) => (
            <Card
              key={t.code}
              role="button"
              tabIndex={0}
              onClick={() => setOpen(t)}
              onKeyDown={(e) => (e.key === "Enter" || e.key === " ") && setOpen(t)}
              className="cursor-pointer transition hover:border-primary"
            >
              <CardContent className="space-y-2 p-4">
                <div className="flex items-start gap-3">
                  <AgentAvatar category={t.avatarCategory} avatarId={t.avatarId} />
                  <div className="min-w-0">
                    <p className="font-semibold">{t.name}</p>
                    <p className="text-xs text-muted-foreground">{CATEGORY_LABELS[t.category]}</p>
                  </div>
                </div>
                <p className="line-clamp-2 text-sm text-muted-foreground">{t.description}</p>
                {t.status === "PRONTA_PARA_USO" ? (
                  <Badge className="bg-emerald-600 hover:bg-emerald-600">Pronta para usar</Badge>
                ) : (
                  <Badge variant="outline" className="border-amber-500 text-amber-700">
                    Falta conectar
                  </Badge>
                )}
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      <TemplateDrawer template={open} onOpenChange={(o) => !o && setOpen(null)} onUsed={onUsed} />
    </div>
  );
}
