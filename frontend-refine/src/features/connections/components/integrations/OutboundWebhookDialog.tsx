"use client";

import { useMemo, useState } from "react";
import { Loader2 } from "lucide-react";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useUsers } from "@/features/identity/users/hooks/useUsers";
import { useChannels } from "@/features/communication/omnichannel/hooks/useOmnichannel";
import { usePipelines } from "@/features/sales/pipeline/hooks/usePipelines";
import { useTags } from "@/features/sales/tag/hooks/useTags";
import { apiError } from "../../hooks/useIntegrations";
import { useEventCatalog, useSaveOutboundWebhook } from "../../hooks/usePlatform";
import type { OutboundFilterKey, OutboundWebhook } from "../../types/platform.types";
import { CopyField } from "./CopyField";

const SELECT = "h-9 w-full rounded-md border border-input bg-background px-2 text-sm";

/** Modal "Novo cadastro" de Enviar avisos: Endereço, Números, Avançado e eventos. */
export function OutboundWebhookDialog({
  open,
  onOpenChange,
  webhook,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  webhook: OutboundWebhook | null;
}) {
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const { data: catalog = [] } = useEventCatalog();
  const { data: channels = [] } = useChannels();
  const { data: pipelines = [] } = usePipelines(open ? companyId : null);
  const { data: tags = [] } = useTags(open ? companyId : null);
  const { data: usersPage } = useUsers({ pageSize: 200 });
  const users = usersPage?.content ?? [];
  const save = useSaveOutboundWebhook();

  const [url, setUrl] = useState(webhook?.url ?? "https://");
  const [allChannels, setAllChannels] = useState((webhook?.channelIds.length ?? 0) === 0);
  const [channelIds, setChannelIds] = useState<string[]>(webhook?.channelIds ?? []);
  const [description, setDescription] = useState(webhook?.description ?? "");
  const [filters, setFilters] = useState<Partial<Record<OutboundFilterKey, string>>>(
    webhook?.filters ?? {},
  );
  const [events, setEvents] = useState<string[]>(webhook?.events ?? []);
  const [active, setActive] = useState(webhook?.active ?? true);
  const [secret, setSecret] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const stages = useMemo(
    () =>
      (pipelines as { id: string; stages?: { id: string; name: string }[] }[]).find(
        (p) => p.id === filters.pipeline_id,
      )?.stages ?? [],
    [pipelines, filters.pipeline_id],
  );

  const toggle = (list: string[], value: string) =>
    list.includes(value) ? list.filter((v) => v !== value) : [...list, value];
  const setFilter = (key: OutboundFilterKey, value: string) =>
    setFilters((f) => {
      const next = { ...f, [key]: value || undefined };
      if (key === "pipeline_id") next.stage_id = undefined;
      return next;
    });

  const submit = async () => {
    setError(null);
    try {
      const saved = await save.mutateAsync({
        id: webhook?.id,
        data: {
          url: url.trim(),
          channelIds: allChannels ? [] : channelIds,
          description: description.trim() || null,
          filters,
          events,
          active,
        },
      });
      if (saved.secret) setSecret(saved.secret);
      else onOpenChange(false);
    } catch (e) {
      setError(apiError(e, "Não foi possível salvar."));
    }
  };

  if (secret) {
    return (
      <Dialog open={open} onOpenChange={onOpenChange}>
        <DialogContent className="sm:max-w-lg">
          <DialogHeader>
            <DialogTitle>Segredo da assinatura</DialogTitle>
          </DialogHeader>
          <p className="text-sm text-muted-foreground">
            Guarde agora: ele não aparece de novo. Use-o para conferir o cabeçalho{" "}
            <code>X-Webhook-Signature</code> (HMAC-SHA256 de <code>timestamp.corpo</code>).
          </p>
          <CopyField value={secret} label="segredo" />
          <div className="flex justify-end">
            <Button onClick={() => onOpenChange(false)}>Pronto</Button>
          </div>
        </DialogContent>
      </Dialog>
    );
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="flex max-h-[90vh] flex-col sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{webhook ? "Editar cadastro" : "Novo cadastro"}</DialogTitle>
        </DialogHeader>
        <div className="flex-1 space-y-4 overflow-y-auto pr-1">
          <Tabs defaultValue="address">
            <TabsList>
              <TabsTrigger value="address">Endereço</TabsTrigger>
              <TabsTrigger value="numbers">Números</TabsTrigger>
              <TabsTrigger value="advanced">Avançado</TabsTrigger>
            </TabsList>
            <TabsContent value="address" className="space-y-2 pt-3">
              <Label htmlFor="wh-url">Endereço que recebe os avisos (POST)</Label>
              <Input
                id="wh-url"
                className="font-mono text-xs"
                value={url}
                onChange={(e) => setUrl(e.target.value)}
              />
              <div className="flex items-center justify-between rounded-md border p-2">
                <Label>Ativo</Label>
                <Switch checked={active} onCheckedChange={setActive} />
              </div>
            </TabsContent>
            <TabsContent value="numbers" className="space-y-2 pt-3">
              <label className="flex items-center gap-2 text-sm">
                <Checkbox
                  checked={allChannels}
                  onCheckedChange={(v) => setAllChannels(v === true)}
                />
                Todos os números (inclusive os cadastrados depois)
              </label>
              {!allChannels &&
                channels.map((c) => (
                  <label key={c.id} className="flex items-center gap-2 pl-6 text-sm">
                    <Checkbox
                      checked={channelIds.includes(c.id)}
                      onCheckedChange={() => setChannelIds(toggle(channelIds, c.id))}
                    />
                    {c.name}
                  </label>
                ))}
            </TabsContent>
            <TabsContent value="advanced" className="space-y-3 pt-3">
              <div className="space-y-1.5">
                <Label htmlFor="wh-desc">Descrição</Label>
                <Input
                  id="wh-desc"
                  maxLength={255}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                />
              </div>
              <p className="text-xs text-muted-foreground">
                Filtros: o aviso só sai quando todos os preenchidos batem.
              </p>
              <div className="grid gap-2 sm:grid-cols-2">
                <select
                  aria-label="Pipeline"
                  className={SELECT}
                  value={filters.pipeline_id ?? ""}
                  onChange={(e) => setFilter("pipeline_id", e.target.value)}
                >
                  <option value="">Pipeline: qualquer</option>
                  {(pipelines as { id: string; name: string }[]).map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.name}
                    </option>
                  ))}
                </select>
                <select
                  aria-label="Etapa"
                  className={SELECT}
                  disabled={!filters.pipeline_id}
                  value={filters.stage_id ?? ""}
                  onChange={(e) => setFilter("stage_id", e.target.value)}
                >
                  <option value="">Etapa: qualquer</option>
                  {stages.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name}
                    </option>
                  ))}
                </select>
                <select
                  aria-label="Etiqueta"
                  className={SELECT}
                  value={filters.tag_id ?? ""}
                  onChange={(e) => setFilter("tag_id", e.target.value)}
                >
                  <option value="">Etiqueta: qualquer</option>
                  {(tags as { id: string; name: string }[]).map((t) => (
                    <option key={t.id} value={t.id}>
                      {t.name}
                    </option>
                  ))}
                </select>
                <select
                  aria-label="Responsável"
                  className={SELECT}
                  value={filters.assignee_id ?? ""}
                  onChange={(e) => setFilter("assignee_id", e.target.value)}
                >
                  <option value="">Responsável: qualquer</option>
                  {users.map((u) => (
                    <option key={u.id} value={u.id}>
                      {u.name}
                    </option>
                  ))}
                </select>
              </div>
            </TabsContent>
          </Tabs>

          <div className="space-y-3">
            <Label>Eventos</Label>
            {catalog.map((group) => {
              const types = group.events.map((e) => e.type);
              const all = types.every((t) => events.includes(t));
              return (
                <div key={group.key} className="rounded-md border p-2">
                  <div className="flex items-center justify-between">
                    <span className="text-sm font-medium">{group.label}</span>
                    <Button
                      type="button"
                      size="sm"
                      variant="ghost"
                      onClick={() =>
                        setEvents(
                          all
                            ? events.filter((e) => !types.includes(e))
                            : Array.from(new Set([...events, ...types])),
                        )
                      }
                    >
                      {all ? "Desmarcar o grupo" : "Marcar o grupo"}
                    </Button>
                  </div>
                  <div className="grid gap-1 sm:grid-cols-2">
                    {group.events.map((e) => (
                      <label key={e.type} className="flex items-center gap-2 text-sm">
                        <Checkbox
                          checked={events.includes(e.type)}
                          onCheckedChange={() => setEvents(toggle(events, e.type))}
                        />
                        {e.label}
                      </label>
                    ))}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
        {error && (
          <p role="alert" className="text-sm text-destructive">
            {error}
          </p>
        )}
        <div className="flex items-center justify-between border-t pt-3">
          <span className="text-sm text-muted-foreground">
            {events.length} {events.length === 1 ? "evento selecionado" : "eventos selecionados"}
          </span>
          <Button
            disabled={!url.trim() || events.length === 0 || save.isPending}
            onClick={() => void submit()}
          >
            {save.isPending && <Loader2 className="mr-1 h-4 w-4 animate-spin" />}
            Salvar
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}
