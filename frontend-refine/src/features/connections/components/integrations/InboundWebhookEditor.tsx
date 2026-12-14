"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { Check, Copy, Loader2, Plus, RefreshCw, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { ROUTES } from "@/lib/constants";
import { useFlows } from "@/features/communication/omnichannel/hooks/useFlows";
import { useInboundWebhook, useRotateInbound, useSaveInbound } from "../../hooks/useIntegrations";
import { inboundUrl } from "../../services/integrations.service";
import type { InboundWebhook } from "../../types/integrations.types";

/** Caminhos de todos os campos simples da amostra, para escolher no mapeamento. */
export function samplePaths(value: unknown, prefix = "$"): string[] {
  if (Array.isArray(value)) {
    return value.length > 0 ? samplePaths(value[0], `${prefix}[0]`) : [];
  }
  if (value && typeof value === "object") {
    return Object.entries(value as Record<string, unknown>).flatMap(([k, v]) =>
      samplePaths(v, `${prefix}.${k}`),
    );
  }
  return prefix === "$" ? [] : [prefix];
}

function PathSelect({
  value,
  onChange,
  label,
  paths,
}: {
  value: string;
  onChange: (v: string) => void;
  label: string;
  paths: string[];
}) {
  return (
    <select
      aria-label={label}
      className="h-9 w-full rounded-md border border-input bg-background px-2 text-sm"
      value={value}
      onChange={(e) => onChange(e.target.value)}
    >
      <option value="">—</option>
      {value && !paths.includes(value) && <option value={value}>{value}</option>}
      {paths.map((p) => (
        <option key={p} value={p}>
          {p}
        </option>
      ))}
    </select>
  );
}

function CopyLink({ url }: { url: string }) {
  const [copied, setCopied] = useState(false);
  return (
    <div className="flex gap-2">
      <Input
        readOnly
        value={url}
        className="font-mono text-xs"
        onFocus={(e) => e.target.select()}
      />
      <Button
        type="button"
        variant="outline"
        onClick={() => {
          void navigator.clipboard?.writeText(url);
          setCopied(true);
        }}
      >
        {copied ? <Check className="h-4 w-4" /> : <Copy className="h-4 w-4" />}
      </Button>
    </div>
  );
}

/** Tela "novo": só o nome; ao salvar, o link é criado e a tela vira a de edição. */
export function NewInboundWebhook() {
  const router = useRouter();
  const save = useSaveInbound();
  const [name, setName] = useState("");
  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-base">Novo link de receber dados</CardTitle>
      </CardHeader>
      <CardContent className="space-y-3">
        <div className="space-y-1.5">
          <Label htmlFor="inbound-name">Nome</Label>
          <Input
            id="inbound-name"
            value={name}
            maxLength={120}
            placeholder="Ex.: Pedidos da loja"
            onChange={(e) => setName(e.target.value)}
          />
        </div>
        <Button
          disabled={!name.trim() || save.isPending}
          onClick={async () => {
            const created = await save.mutateAsync({ data: { name: name.trim() } });
            if (created.token) sessionStorage.setItem(`inbound-token:${created.id}`, created.token);
            router.replace(`${ROUTES.INTEGRATIONS_INBOUND}/${created.id}`);
          }}
        >
          {save.isPending && <Loader2 className="mr-1 h-4 w-4 animate-spin" />}
          Criar link
        </Button>
      </CardContent>
    </Card>
  );
}

/** Edição: link, amostra recebida (atualiza sozinha), mapeamento e fluxo. */
export function InboundWebhookEditor({ id }: { id: string }) {
  const [token, setToken] = useState<string | null>(null);
  useEffect(() => {
    // O token completo só existe logo após criar/gerar: guardado só nesta aba do navegador.
    setToken(sessionStorage.getItem(`inbound-token:${id}`));
  }, [id]);

  const [waiting, setWaiting] = useState(true);
  const { data: webhook, isLoading } = useInboundWebhook(id, waiting);
  useEffect(() => {
    if (webhook?.sampleReceivedAt) setWaiting(false);
  }, [webhook?.sampleReceivedAt]);

  if (isLoading || !webhook) {
    return <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />;
  }
  return (
    <EditorBody
      key={webhook.id}
      webhook={webhook}
      token={token}
      onNewToken={(t) => {
        sessionStorage.setItem(`inbound-token:${id}`, t);
        setToken(t);
        setWaiting(true);
      }}
      waiting={waiting}
      onWaitAgain={() => setWaiting(true)}
    />
  );
}

function EditorBody({
  webhook,
  token,
  onNewToken,
  waiting,
  onWaitAgain,
}: {
  webhook: InboundWebhook;
  token: string | null;
  onNewToken: (token: string) => void;
  waiting: boolean;
  onWaitAgain: () => void;
}) {
  const save = useSaveInbound();
  const rotate = useRotateInbound();
  const { data: flows = [] } = useFlows();
  const [name, setName] = useState(webhook.name);
  const [active, setActive] = useState(webhook.status === "ACTIVE");
  const [phone, setPhone] = useState(webhook.fieldMapping.phone ?? "");
  const [contactName, setContactName] = useState(webhook.fieldMapping.name ?? "");
  const [vars, setVars] = useState<{ name: string; path: string }[]>(
    Object.entries(webhook.fieldMapping.variables ?? {}).map(([n, path]) => ({ name: n, path })),
  );
  const [flowId, setFlowId] = useState(webhook.flowId ?? "");
  const paths = useMemo(() => samplePaths(webhook.samplePayload), [webhook.samplePayload]);

  return (
    <div className="space-y-4">
      <Card>
        <CardHeader>
          <CardTitle className="text-base">Endereço do link</CardTitle>
        </CardHeader>
        <CardContent className="space-y-2">
          {token ? (
            <>
              <CopyLink url={inboundUrl(token)} />
              <p className="text-xs text-muted-foreground">
                Copie agora: por segurança, o link completo não aparece de novo. O outro sistema
                deve fazer um POST com JSON neste endereço.
              </p>
            </>
          ) : (
            <p className="text-sm text-muted-foreground">
              Link terminado em <span className="font-mono">{webhook.tokenPrefix}…</span>. O
              endereço completo só aparece ao gerar um link novo.
            </p>
          )}
          <Button
            variant="outline"
            size="sm"
            disabled={rotate.isPending}
            onClick={async () => {
              const r = await rotate.mutateAsync(webhook.id);
              if (r.token) onNewToken(r.token);
            }}
          >
            <RefreshCw className="mr-1 h-4 w-4" /> Gerar link novo
          </Button>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="text-base">Amostra recebida</CardTitle>
        </CardHeader>
        <CardContent className="space-y-2">
          {webhook.samplePayload ? (
            <>
              <p className="text-xs text-muted-foreground">
                Recebida em {new Date(webhook.sampleReceivedAt ?? "").toLocaleString("pt-BR")}.
              </p>
              <pre className="max-h-64 overflow-auto rounded-md bg-muted p-3 text-xs">
                {JSON.stringify(webhook.samplePayload, null, 2)}
              </pre>
              {!waiting && (
                <Button size="sm" variant="ghost" onClick={onWaitAgain}>
                  Esperar outro envio
                </Button>
              )}
            </>
          ) : (
            <p className="flex items-center gap-2 text-sm text-muted-foreground">
              <Loader2 className="h-4 w-4 animate-spin" /> Aguardando o primeiro envio… a tela
              atualiza sozinha.
            </p>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="text-base">O que fazer com os dados</CardTitle>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="inbound-edit-name">Nome</Label>
              <Input
                id="inbound-edit-name"
                value={name}
                maxLength={120}
                onChange={(e) => setName(e.target.value)}
              />
            </div>
            <div className="flex items-center justify-between gap-2 rounded-md border p-2">
              <Label>Link ativo</Label>
              <Switch checked={active} onCheckedChange={setActive} />
            </div>
            <div className="space-y-1.5">
              <Label>Telefone do contato</Label>
              <PathSelect
                paths={paths}
                value={phone}
                onChange={setPhone}
                label="Campo do telefone"
              />
            </div>
            <div className="space-y-1.5">
              <Label>Nome do contato</Label>
              <PathSelect
                paths={paths}
                value={contactName}
                onChange={setContactName}
                label="Campo do nome"
              />
            </div>
          </div>
          <div className="space-y-2">
            <Label>Variáveis para o fluxo ({"{{variavel.nome}}"})</Label>
            {vars.map((v, i) => (
              <div key={i} className="flex gap-2">
                <Input
                  aria-label={`Nome da variável ${i + 1}`}
                  className="w-40"
                  value={v.name}
                  placeholder="pedido"
                  onChange={(e) =>
                    setVars(vars.map((x, j) => (j === i ? { ...x, name: e.target.value } : x)))
                  }
                />
                <PathSelect
                  paths={paths}
                  label={`Campo da variável ${i + 1}`}
                  value={v.path}
                  onChange={(path) => setVars(vars.map((x, j) => (j === i ? { ...x, path } : x)))}
                />
                <Button
                  variant="ghost"
                  size="icon"
                  aria-label="Remover variável"
                  onClick={() => setVars(vars.filter((_, j) => j !== i))}
                >
                  <Trash2 className="h-4 w-4" />
                </Button>
              </div>
            ))}
            <Button
              size="sm"
              variant="outline"
              onClick={() => setVars([...vars, { name: "", path: "" }])}
            >
              <Plus className="mr-1 h-4 w-4" /> Variável
            </Button>
          </div>
          <div className="space-y-1.5">
            <Label>Fluxo disparado na conversa do telefone</Label>
            <select
              aria-label="Fluxo"
              className="h-9 w-full rounded-md border border-input bg-background px-2 text-sm"
              value={flowId}
              onChange={(e) => setFlowId(e.target.value)}
            >
              <option value="">Nenhum (só guardar o histórico)</option>
              {flows.map((f) => (
                <option key={f.id} value={f.id}>
                  {f.name}
                </option>
              ))}
            </select>
            <p className="text-xs text-muted-foreground">
              O fluxo roda na conversa mais recente com o telefone recebido.
            </p>
          </div>
          <div className="flex justify-end">
            <Button
              disabled={!name.trim() || save.isPending}
              onClick={() =>
                save.mutate({
                  id: webhook.id,
                  data: {
                    name: name.trim(),
                    status: active ? "ACTIVE" : "PAUSED",
                    flowId: flowId || null,
                    fieldMapping: {
                      phone: phone || null,
                      name: contactName || null,
                      variables: Object.fromEntries(
                        vars
                          .filter((v) => v.name.trim() && v.path)
                          .map((v) => [v.name.trim(), v.path]),
                      ),
                    },
                  },
                })
              }
            >
              Salvar
            </Button>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
