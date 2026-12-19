"use client";

import { useMemo, useState } from "react";
import Link from "next/link";
import { ExternalLink, Search, Sparkles } from "lucide-react";
import { toast } from "sonner";
import { PageTitle } from "@/components/common/PageTitle";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { ROUTES } from "@/lib/constants";
import { useAgentTemplates } from "@/features/automation/agents/hooks/useAgents";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import { AppIcon } from "./AppIcon";
import { APP_CATALOG, APP_GROUPS, SYSTEM_MODULES, type AppItem } from "../catalog";

const ALL = "ALL";
const INTEREST_KEY = "crm.apps.interest";

export function filterApps(apps: AppItem[], group: string, search: string): AppItem[] {
  const term = search.trim().toLowerCase();
  return apps.filter(
    (a) =>
      (group === ALL || a.group === group) &&
      (!term || a.name.toLowerCase().includes(term) || a.description.toLowerCase().includes(term)),
  );
}

function registerInterest(app: AppItem) {
  try {
    const list = JSON.parse(localStorage.getItem(INTEREST_KEY) ?? "[]") as string[];
    if (!list.includes(app.code))
      localStorage.setItem(INTEREST_KEY, JSON.stringify([...list, app.code]));
  } catch {
    // localStorage indisponível: só avisa.
  }
  toast.success(`Anotamos seu interesse em ${app.name}.`);
}

function AppCard({ app, templatesCount }: { app: AppItem; templatesCount: number }) {
  return (
    <Card>
      <CardContent className="flex h-full flex-col gap-2 p-4">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-3">
            <AppIcon code={app.code} name={app.name} />
            <p className="font-semibold">{app.name}</p>
          </div>
          {app.status === "EM_BREVE" ? (
            <Badge variant="outline">Em breve</Badge>
          ) : (
            <Badge variant="secondary">Disponível</Badge>
          )}
        </div>
        <p className="flex-1 text-sm text-muted-foreground">{app.description}</p>
        <div className="flex flex-wrap items-center gap-2">
          {app.status === "EM_BREVE" ? (
            <Button size="sm" variant="outline" onClick={() => registerInterest(app)}>
              Tenho interesse
            </Button>
          ) : app.href.startsWith("http") ? (
            <Button size="sm" variant="outline" asChild>
              <a href={app.href} target="_blank" rel="noreferrer">
                Conectar
                <ExternalLink className="ml-1 h-3 w-3" />
              </a>
            </Button>
          ) : (
            <Button size="sm" variant="outline" asChild>
              <Link href={app.href}>Conectar</Link>
            </Button>
          )}
          {app.dependency && templatesCount > 0 && (
            <Link
              href={`${ROUTES.SETTINGS_AGENTS}?tab=prontas&integration=${app.dependency}`}
              className="flex items-center gap-1 text-xs font-medium text-primary hover:underline"
            >
              <Sparkles className="h-3 w-3" />
              IAs para este app ({templatesCount})
            </Link>
          )}
        </div>
      </CardContent>
    </Card>
  );
}

/** Central de Apps: integrações agrupadas por categoria e módulos do sistema. */
export function AppsCenterPage() {
  const { can } = useAuthorization();
  const { isEnabled } = useActiveCompanyModules();
  // As IAs prontas só interessam a quem configura os agentes.
  const { data: templates = [] } = useAgentTemplates(can("ai:agent-config"));
  const [group, setGroup] = useState<string>(ALL);
  const [search, setSearch] = useState("");

  const countByDependency = useMemo(() => {
    const map = new Map<string, number>();
    templates.forEach((t) =>
      t.dependencies.forEach((d) => map.set(d.code, (map.get(d.code) ?? 0) + 1)),
    );
    return map;
  }, [templates]);

  // Cada app aparece só para quem pode abri-lo e com o módulo ligado.
  const allowed = APP_CATALOG.filter(
    (a) => can(a.permission) && (!a.module || isEnabled(a.module)),
  );
  const apps = filterApps(allowed, group, search);
  const groups = APP_GROUPS.filter((g) => apps.some((a) => a.group === g));

  return (
    <div className="w-full space-y-4">
      <div>
        <PageTitle>Central de Apps</PageTitle>
        <p className="text-sm text-muted-foreground">Conecte o CRM às ferramentas que você usa.</p>
      </div>
      <Tabs defaultValue="apps">
        <TabsList>
          <TabsTrigger value="apps">Apps</TabsTrigger>
          <TabsTrigger value="modulos">Módulos</TabsTrigger>
        </TabsList>
        <TabsContent value="apps" className="space-y-6 pt-2">
          <div className="flex flex-wrap gap-2">
            <Select value={group} onValueChange={setGroup}>
              <SelectTrigger className="w-56" aria-label="Categoria">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={ALL}>Todas as categorias</SelectItem>
                {APP_GROUPS.map((g) => (
                  <SelectItem key={g} value={g}>
                    {g}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <div className="relative min-w-60 flex-1">
              <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
              <Input
                className="pl-8"
                placeholder="Buscar app"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
          </div>
          {groups.length === 0 && (
            <p className="py-8 text-center text-sm text-muted-foreground">Nenhum app encontrado.</p>
          )}
          {groups.map((g) => (
            <section key={g} className="space-y-2">
              <h2 className="font-semibold">{g}</h2>
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 2xl:grid-cols-5">
                {apps
                  .filter((a) => a.group === g)
                  .map((a) => (
                    <AppCard
                      key={a.code}
                      app={a}
                      templatesCount={a.dependency ? (countByDependency.get(a.dependency) ?? 0) : 0}
                    />
                  ))}
              </div>
            </section>
          ))}
        </TabsContent>
        <TabsContent value="modulos" className="pt-2">
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 2xl:grid-cols-5">
            {SYSTEM_MODULES.map((m) => (
              <Card key={m.name}>
                <CardContent className="space-y-2 p-4">
                  <div className="flex items-center gap-3">
                    <AppIcon code={m.name} name={m.name} />
                    <p className="font-semibold">{m.name}</p>
                  </div>
                  <p className="text-sm text-muted-foreground">{m.description}</p>
                  <Button size="sm" variant="outline" asChild>
                    <Link href={m.href}>Abrir</Link>
                  </Button>
                </CardContent>
              </Card>
            ))}
          </div>
        </TabsContent>
      </Tabs>
    </div>
  );
}
