"use client";

import { useMemo, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  addDays,
  addMonths,
  eachDayOfInterval,
  endOfMonth,
  endOfWeek,
  format,
  isSameDay,
  isSameMonth,
  startOfMonth,
  startOfWeek,
  subMonths,
} from "date-fns";
import { ptBR } from "date-fns/locale";
import { CalendarDays, ChevronLeft, ChevronRight, List, Plus, Clock3 } from "lucide-react";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useChannels } from "@/features/communication/omnichannel/hooks/useOmnichannel";
import {
  usePublicationCounts,
  usePublications,
  useDeletePublication,
} from "@/features/automation/publications/hooks/usePublications";
import type { Publication } from "@/features/automation/publications/types/publication.types";
import type { Channel } from "@/features/communication/omnichannel/types/omnichannel.types";
import { PageTitle } from "@/components/common/PageTitle";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Badge } from "@/components/ui/badge";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { ROUTES } from "@/lib/constants";

const STATUS_LABEL: Record<string, string> = {
  DRAFT: "Rascunho",
  SCHEDULED: "Agendado",
  PUBLISHED: "Publicado",
  FAILED: "Falhou",
};
const STATUS_VARIANT: Record<string, "secondary" | "default" | "destructive" | "outline"> = {
  DRAFT: "secondary",
  SCHEDULED: "outline",
  PUBLISHED: "default",
  FAILED: "destructive",
};

function monthRange(date: Date) {
  const from = format(startOfMonth(date), "yyyy-MM-dd");
  const to = format(endOfMonth(date), "yyyy-MM-dd");
  return { from, to };
}

export default function PublicationsPage() {
  const router = useRouter();
  const { user } = useAuth();
  const { can } = useAuthorization();
  const companyId = user?.companyId ?? null;
  const [view, setView] = useState<"month" | "week" | "list">("month");
  const [cursor, setCursor] = useState(new Date());
  const [account, setAccount] = useState("all");
  const range = useMemo(() => monthRange(cursor), [cursor]);
  const { data: publications = [] } = usePublications(companyId, {
    from: range.from,
    to: range.to,
  });
  const { data: counts } = usePublicationCounts(companyId, { from: range.from, to: range.to });
  const { data: channels = [] } = useChannels();
  const del = useDeletePublication(companyId);

  const metaChannels = (channels || []).filter((c: Channel) => {
    const t = String(c.type).toUpperCase();
    const p = String(c.provider).toUpperCase();
    return (
      (t === "INSTAGRAM" || t === "FACEBOOK") &&
      (p.includes("META") || p.includes("FACEBOOK") || p.includes("INSTAGRAM") || p === "SIMULATED")
    );
  });
  const connectedMeta = metaChannels.filter(
    (c: Channel) => String(c.status).toUpperCase() === "ACTIVE",
  );

  const filtered = publications.filter(
    (p) => account === "all" || p.targets.some((t) => t.channelId === account),
  );
  const days = eachDayOfInterval({
    start: startOfWeek(startOfMonth(cursor), { weekStartsOn: 0 }),
    end: endOfWeek(endOfMonth(cursor), { weekStartsOn: 0 }),
  });
  const weekDays = eachDayOfInterval({
    start: startOfWeek(cursor, { weekStartsOn: 0 }),
    end: endOfWeek(cursor, { weekStartsOn: 0 }),
  });
  const hours = Array.from({ length: 24 }, (_, i) => i);
  const today = new Date();
  const tomorrow = addDays(today, 1);
  const upcoming = filtered
    .filter(
      (p) => p.scheduledAt && new Date(p.scheduledAt) >= startOfWeek(today, { weekStartsOn: 1 }),
    )
    .sort((a, b) => (a.scheduledAt || "").localeCompare(b.scheduledAt || ""));
  const todayItems = upcoming.filter(
    (p) => p.scheduledAt && isSameDay(new Date(p.scheduledAt), today),
  );
  const tomorrowItems = upcoming.filter(
    (p) => p.scheduledAt && isSameDay(new Date(p.scheduledAt), tomorrow),
  );

  const canCreate = can("publication:create");
  const monthLabel = format(cursor, "MMMM yyyy", { locale: ptBR });

  function pubsOnDay(day: Date) {
    return filtered.filter((p) => {
      const d = p.scheduledAt
        ? new Date(p.scheduledAt)
        : p.publishedAt
          ? new Date(p.publishedAt)
          : null;
      return d ? isSameDay(d, day) : false;
    });
  }

  return (
    <div className="space-y-6">
      <div className="flex items-start justify-between gap-4">
        <div>
          <PageTitle>Publicações</PageTitle>
          <p className="mt-1 text-sm text-muted-foreground">
            Posts, Reels e Stories no Instagram e no Facebook
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Popover>
            <PopoverTrigger asChild>
              <Button variant="outline" className="min-w-[180px] justify-between">
                {account === "all"
                  ? "Todas as contas"
                  : connectedMeta.find((c: Channel) => c.id === account)?.name || "Conta"}
              </Button>
            </PopoverTrigger>
            <PopoverContent className="w-72" align="end">
              {connectedMeta.length === 0 ? (
                <div className="space-y-2 text-sm">
                  <p className="font-medium">Nenhuma conta conectada</p>
                  <p className="text-muted-foreground">
                    Conecte Instagram ou Facebook para publicar.
                  </p>
                  <Link href={ROUTES.CHANNELS} className="text-primary underline">
                    Ir para canais
                  </Link>
                </div>
              ) : (
                <div className="space-y-1">
                  <button
                    className={`w-full rounded px-2 py-1.5 text-left text-sm hover:bg-muted ${account === "all" ? "bg-muted" : ""}`}
                    onClick={() => setAccount("all")}
                  >
                    Todas as contas
                  </button>
                  {connectedMeta.map((c: Channel) => (
                    <button
                      key={c.id}
                      className={`w-full rounded px-2 py-1.5 text-left text-sm hover:bg-muted ${account === c.id ? "bg-muted" : ""}`}
                      onClick={() => setAccount(c.id)}
                    >
                      <div className="font-medium">{c.name}</div>
                      <div className="text-xs text-muted-foreground">{c.type}</div>
                    </button>
                  ))}
                </div>
              )}
            </PopoverContent>
          </Popover>
          {canCreate && (
            <Button onClick={() => router.push(ROUTES.PUBLICATIONS_NEW)}>
              <Plus className="mr-2 h-4 w-4" />
              Criar publicação
            </Button>
          )}
        </div>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {[
          { label: "Agendados", value: counts?.scheduled ?? 0 },
          { label: "Publicados", value: counts?.published ?? 0 },
          { label: "Falharam", value: counts?.failed ?? 0 },
          { label: "Rascunhos", value: counts?.drafts ?? 0 },
        ].map((k) => (
          <Card key={k.label}>
            <CardContent className="p-4">
              <p className="text-sm text-muted-foreground">{k.label}</p>
              <p className="mt-2 text-2xl font-semibold">{k.value}</p>
            </CardContent>
          </Card>
        ))}
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <Tabs value={view} onValueChange={(v) => setView(v as typeof view)}>
          <TabsList>
            <TabsTrigger value="month">
              <CalendarDays className="mr-2 h-4 w-4" />
              Mês
            </TabsTrigger>
            <TabsTrigger value="week">
              <Clock3 className="mr-2 h-4 w-4" />
              Semana
            </TabsTrigger>
            <TabsTrigger value="list">
              <List className="mr-2 h-4 w-4" />
              Lista
            </TabsTrigger>
          </TabsList>
        </Tabs>
        <div className="ml-auto flex items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => setCursor(new Date())}>
            Hoje
          </Button>
          <Button variant="outline" size="icon" onClick={() => setCursor(subMonths(cursor, 1))}>
            <ChevronLeft className="h-4 w-4" />
          </Button>
          <div className="min-w-[160px] text-center text-sm font-medium capitalize">
            {monthLabel}
          </div>
          <Button variant="outline" size="icon" onClick={() => setCursor(addMonths(cursor, 1))}>
            <ChevronRight className="h-4 w-4" />
          </Button>
        </div>
      </div>

      {view === "month" && (
        <div className="grid gap-6 xl:grid-cols-[1fr_320px]">
          <Card>
            <CardContent className="p-4">
              <div className="grid grid-cols-7 gap-px overflow-hidden rounded-md bg-border">
                {["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"].map((d) => (
                  <div
                    key={d}
                    className="bg-muted/50 p-2 text-center text-xs font-medium text-muted-foreground"
                  >
                    {d}
                  </div>
                ))}
                {days.map((day) => {
                  const items = pubsOnDay(day);
                  return (
                    <div
                      key={day.toISOString()}
                      className={`min-h-[110px] bg-background p-2 ${!isSameMonth(day, cursor) ? "bg-muted/20 text-muted-foreground/50" : ""}`}
                    >
                      <div
                        className={`text-xs font-medium ${isSameDay(day, today) ? "text-primary" : ""}`}
                      >
                        {format(day, "d")}
                      </div>
                      <div className="mt-2 space-y-1">
                        {items.slice(0, 3).map((p) => (
                          <button
                            key={p.id}
                            onClick={() => router.push(ROUTES.PUBLICATIONS_NEW + `?id=${p.id}`)}
                            className="block w-full truncate rounded bg-primary/10 px-1.5 py-1 text-left text-[11px] text-primary hover:bg-primary/15"
                          >
                            {p.title || p.type}
                          </button>
                        ))}
                        {items.length > 3 && (
                          <div className="text-[11px] text-muted-foreground">
                            +{items.length - 3} mais
                          </div>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            </CardContent>
          </Card>
          <Card>
            <CardContent className="space-y-4 p-4">
              <div>
                <h3 className="font-semibold">Próximas</h3>
              </div>
              <div className="space-y-3">
                <div>
                  <p className="text-sm font-medium">Hoje</p>
                  <div className="mt-2 space-y-2">
                    {todayItems.length ? (
                      todayItems.map((p) => <UpcomingItem key={p.id} p={p} />)
                    ) : (
                      <p className="text-sm text-muted-foreground">Nada para hoje.</p>
                    )}
                  </div>
                </div>
                <div>
                  <p className="text-sm font-medium">Amanhã</p>
                  <div className="mt-2 space-y-2">
                    {tomorrowItems.length ? (
                      tomorrowItems.map((p) => <UpcomingItem key={p.id} p={p} />)
                    ) : (
                      <p className="text-sm text-muted-foreground">Nada para amanhã.</p>
                    )}
                  </div>
                </div>
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      {view === "week" && (
        <Card>
          <CardContent className="overflow-auto p-4">
            <div className="min-w-[900px]">
              <div className="grid grid-cols-[80px_repeat(7,1fr)] border-b">
                <div className="p-2 text-xs text-muted-foreground" />
                {weekDays.map((d) => (
                  <div
                    key={d.toISOString()}
                    className={`p-2 text-center text-sm ${isSameDay(d, today) ? "font-semibold text-primary" : ""}`}
                  >
                    <div>{format(d, "EEE", { locale: ptBR })}</div>
                    <div className="text-xs text-muted-foreground">{format(d, "dd/MM")}</div>
                  </div>
                ))}
              </div>
              {hours.map((h) => (
                <div key={h} className="grid min-h-[52px] grid-cols-[80px_repeat(7,1fr)] border-b">
                  <div className="border-r p-2 text-xs text-muted-foreground">
                    {String(h).padStart(2, "0")}:00
                  </div>
                  {weekDays.map((d) => {
                    const items = filtered.filter(
                      (p) =>
                        p.scheduledAt &&
                        isSameDay(new Date(p.scheduledAt), d) &&
                        new Date(p.scheduledAt).getHours() === h,
                    );
                    return (
                      <div key={d.toISOString() + h} className="space-y-1 border-r p-1">
                        {items.map((p) => (
                          <button
                            key={p.id}
                            onClick={() => router.push(ROUTES.PUBLICATIONS_NEW + `?id=${p.id}`)}
                            className="block w-full truncate rounded bg-primary/10 px-1 py-1 text-left text-[11px] text-primary"
                          >
                            {p.title || p.type}
                          </button>
                        ))}
                      </div>
                    );
                  })}
                </div>
              ))}
            </div>
          </CardContent>
        </Card>
      )}

      {view === "list" && (
        <Card>
          <CardContent className="p-0">
            {filtered.length === 0 ? (
              <div className="py-14 text-center text-sm text-muted-foreground">
                Nada em {monthLabel}.
              </div>
            ) : (
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Publicação</TableHead>
                    <TableHead>Canais</TableHead>
                    <TableHead>Quando</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead className="text-right">Ações</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {filtered.map((p) => (
                    <TableRow key={p.id}>
                      <TableCell>
                        <div className="font-medium">{p.title || "(Sem título)"}</div>
                        <div className="text-xs text-muted-foreground">{p.type}</div>
                      </TableCell>
                      <TableCell className="text-sm text-muted-foreground">
                        {p.targets.map((t) => t.channelType).join(", ") || "—"}
                      </TableCell>
                      <TableCell className="text-sm text-muted-foreground">
                        {p.scheduledAt
                          ? format(new Date(p.scheduledAt), "dd/MM/yyyy HH:mm")
                          : p.publishedAt
                            ? format(new Date(p.publishedAt), "dd/MM/yyyy HH:mm")
                            : "—"}
                      </TableCell>
                      <TableCell>
                        <Badge variant={STATUS_VARIANT[p.status] || "secondary"}>
                          {STATUS_LABEL[p.status] || p.status}
                        </Badge>
                      </TableCell>
                      <TableCell className="space-x-2 text-right">
                        <Button
                          variant="ghost"
                          size="sm"
                          onClick={() => router.push(ROUTES.PUBLICATIONS_NEW + `?id=${p.id}`)}
                        >
                          Editar
                        </Button>
                        {can("publication:delete") && (
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => {
                              if (confirm("Excluir publicação?")) del.mutate(p.id);
                            }}
                          >
                            Excluir
                          </Button>
                        )}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            )}
          </CardContent>
        </Card>
      )}
    </div>
  );
}

function UpcomingItem({ p }: { p: Publication }) {
  return (
    <div className="rounded-md border p-2">
      <div className="flex items-center justify-between gap-2">
        <p className="truncate text-sm font-medium">{p.title || p.type}</p>
        <Badge variant={STATUS_VARIANT[p.status] || "secondary"} className="shrink-0">
          {STATUS_LABEL[p.status] || p.status}
        </Badge>
      </div>
      <p className="mt-1 text-xs text-muted-foreground">
        {p.scheduledAt ? format(new Date(p.scheduledAt), "HH:mm") : ""} ·{" "}
        {p.targets.map((t) => t.channelType).join(", ")}
      </p>
    </div>
  );
}
