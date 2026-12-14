"use client";

import { useState } from "react";
import { Loader2, Plus, Trash2 } from "lucide-react";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { useSaveConnection } from "../../hooks/useIntegrations";
import type {
  AuthConfig,
  AuthType,
  ExternalConnection,
  HttpMethod,
} from "../../types/integrations.types";

type Pair = { key: string; value: string };

const toPairs = (m?: Record<string, string>): Pair[] =>
  Object.entries(m ?? {}).map(([key, value]) => ({ key, value }));
const toMap = (pairs: Pair[]) =>
  Object.fromEntries(pairs.filter((p) => p.key.trim()).map((p) => [p.key.trim(), p.value]));

function PairsEditor({
  pairs,
  onChange,
  keyPlaceholder,
  valuePlaceholder,
}: {
  pairs: Pair[];
  onChange: (pairs: Pair[]) => void;
  keyPlaceholder: string;
  valuePlaceholder: string;
}) {
  return (
    <div className="space-y-2">
      {pairs.map((p, i) => (
        <div key={i} className="flex gap-2">
          <Input
            aria-label={`Nome ${i + 1}`}
            value={p.key}
            placeholder={keyPlaceholder}
            onChange={(e) =>
              onChange(pairs.map((x, j) => (j === i ? { ...x, key: e.target.value } : x)))
            }
          />
          <Input
            aria-label={`Valor ${i + 1}`}
            value={p.value}
            placeholder={valuePlaceholder}
            onChange={(e) =>
              onChange(pairs.map((x, j) => (j === i ? { ...x, value: e.target.value } : x)))
            }
          />
          <Button
            type="button"
            variant="ghost"
            size="icon"
            aria-label="Remover"
            onClick={() => onChange(pairs.filter((_, j) => j !== i))}
          >
            <Trash2 className="h-4 w-4" />
          </Button>
        </div>
      ))}
      <Button
        type="button"
        size="sm"
        variant="outline"
        onClick={() => onChange([...pairs, { key: "", value: "" }])}
      >
        <Plus className="mr-1 h-4 w-4" /> Adicionar
      </Button>
    </div>
  );
}

const VARIABLES_HINT =
  "Use {{contato.nome}}, {{contato.telefone}}, {{mensagem.texto}} ou {{variavel.x}}.";

/** Modal "Nova conexão": Parâmetros, Autenticação, Cabeçalhos e Corpo. */
export function ConnectionDialog({
  open,
  onOpenChange,
  connection,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  connection: ExternalConnection | null;
}) {
  const save = useSaveConnection();
  const [name, setName] = useState(connection?.name ?? "");
  const [method, setMethod] = useState<HttpMethod>(connection?.method ?? "GET");
  const [url, setUrl] = useState(connection?.url ?? "https://");
  const [params, setParams] = useState<Pair[]>(toPairs(connection?.queryParams));
  const [authType, setAuthType] = useState<AuthType>(
    connection && connection.authType !== "ILEGIVEL" ? connection.authType : "NONE",
  );
  const [authTouched, setAuthTouched] = useState(!connection);
  const [auth, setAuth] = useState<AuthConfig>({ type: "NONE" });
  const [headers, setHeaders] = useState<Pair[]>(
    (connection?.headerNames ?? []).map((key) => ({ key, value: "" })),
  );
  const [headersTouched, setHeadersTouched] = useState(!connection);
  const [body, setBody] = useState(connection?.bodyTemplate ?? "");
  const [show, setShow] = useState(connection?.showInConversation ?? false);
  const [error, setError] = useState<string | null>(null);

  const submit = async () => {
    setError(null);
    try {
      await save.mutateAsync({
        id: connection?.id,
        data: {
          name: name.trim(),
          method,
          url: url.trim(),
          queryParams: toMap(params),
          auth: authTouched ? { ...auth, type: authType } : undefined,
          headers: headersTouched ? toMap(headers) : undefined,
          bodyTemplate: method === "GET" ? null : body || null,
          showInConversation: show,
        },
      });
      onOpenChange(false);
    } catch (e) {
      setError(
        (e as { response?: { data?: { message?: string } } })?.response?.data?.message ??
          "Não foi possível salvar.",
      );
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{connection ? "Editar conexão" : "Nova conexão"}</DialogTitle>
        </DialogHeader>
        <div className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="conn-name">Nome</Label>
            <Input
              id="conn-name"
              value={name}
              maxLength={120}
              placeholder="Ex.: Consultar pedido"
              onChange={(e) => setName(e.target.value)}
            />
          </div>
          <div className="flex gap-2">
            <select
              aria-label="Método"
              className="h-9 rounded-md border border-input bg-background px-2 text-sm"
              value={method}
              onChange={(e) => setMethod(e.target.value as HttpMethod)}
            >
              {(["GET", "POST", "PUT", "PATCH", "DELETE"] as HttpMethod[]).map((m) => (
                <option key={m}>{m}</option>
              ))}
            </select>
            <Input
              aria-label="Endereço"
              className="font-mono text-xs"
              value={url}
              onChange={(e) => setUrl(e.target.value)}
            />
          </div>
          <p className="text-xs text-muted-foreground">{VARIABLES_HINT}</p>

          <Tabs defaultValue="params">
            <TabsList>
              <TabsTrigger value="params">Parâmetros</TabsTrigger>
              <TabsTrigger value="auth">Autenticação</TabsTrigger>
              <TabsTrigger value="headers">Cabeçalhos</TabsTrigger>
              <TabsTrigger value="body" disabled={method === "GET"}>
                Corpo
              </TabsTrigger>
            </TabsList>
            <TabsContent value="params" className="pt-3">
              <PairsEditor
                pairs={params}
                onChange={setParams}
                keyPlaceholder="cpf"
                valuePlaceholder="{{variavel.cpf}}"
              />
            </TabsContent>
            <TabsContent value="auth" className="space-y-3 pt-3">
              <select
                aria-label="Tipo de autenticação"
                className="h-9 w-full rounded-md border border-input bg-background px-2 text-sm"
                value={authType}
                onChange={(e) => {
                  setAuthType(e.target.value as AuthType);
                  setAuthTouched(true);
                }}
              >
                <option value="NONE">Sem autenticação</option>
                <option value="BEARER">Bearer token</option>
                <option value="BASIC">Usuário e senha (Basic)</option>
                <option value="API_KEY">Chave no cabeçalho</option>
              </select>
              {connection && !authTouched && authType !== "NONE" && (
                <p className="text-xs text-muted-foreground">
                  Credencial guardada cifrada. Troque o tipo ou preencha para substituir.
                </p>
              )}
              {authType === "BEARER" && (
                <Input
                  type="password"
                  aria-label="Token"
                  placeholder="Token"
                  autoComplete="off"
                  onChange={(e) => {
                    setAuth({ type: "BEARER", token: e.target.value });
                    setAuthTouched(true);
                  }}
                />
              )}
              {authType === "BASIC" && (
                <div className="grid gap-2 sm:grid-cols-2">
                  <Input
                    aria-label="Usuário"
                    placeholder="Usuário"
                    onChange={(e) => {
                      setAuth({ ...auth, type: "BASIC", username: e.target.value });
                      setAuthTouched(true);
                    }}
                  />
                  <Input
                    type="password"
                    aria-label="Senha"
                    placeholder="Senha"
                    autoComplete="off"
                    onChange={(e) => {
                      setAuth({ ...auth, type: "BASIC", password: e.target.value });
                      setAuthTouched(true);
                    }}
                  />
                </div>
              )}
              {authType === "API_KEY" && (
                <div className="grid gap-2 sm:grid-cols-2">
                  <Input
                    aria-label="Nome do cabeçalho"
                    placeholder="X-Api-Key"
                    onChange={(e) => {
                      setAuth({ ...auth, type: "API_KEY", headerName: e.target.value });
                      setAuthTouched(true);
                    }}
                  />
                  <Input
                    type="password"
                    aria-label="Chave"
                    placeholder="Chave"
                    autoComplete="off"
                    onChange={(e) => {
                      setAuth({ ...auth, type: "API_KEY", headerValue: e.target.value });
                      setAuthTouched(true);
                    }}
                  />
                </div>
              )}
            </TabsContent>
            <TabsContent value="headers" className="space-y-2 pt-3">
              {connection && !headersTouched && headers.length > 0 && (
                <p className="text-xs text-muted-foreground">
                  Os valores estão guardados cifrados. Editar aqui substitui todos os cabeçalhos.
                </p>
              )}
              <PairsEditor
                pairs={headers}
                onChange={(p) => {
                  setHeaders(p);
                  setHeadersTouched(true);
                }}
                keyPlaceholder="Accept"
                valuePlaceholder="application/json"
              />
            </TabsContent>
            <TabsContent value="body" className="pt-3">
              <Textarea
                aria-label="Corpo"
                rows={6}
                className="font-mono text-xs"
                value={body}
                placeholder={'{"telefone": "{{contato.telefone}}"}'}
                onChange={(e) => setBody(e.target.value)}
              />
            </TabsContent>
          </Tabs>

          <div className="flex items-center justify-between gap-4 rounded-md border p-3">
            <div>
              <Label>Mostrar na conversa</Label>
              <p className="text-xs text-muted-foreground">
                Aparece no botão &quot;Consultar sistema&quot; dentro das Conversas.
              </p>
            </div>
            <Switch checked={show} onCheckedChange={setShow} />
          </div>

          {error && (
            <p role="alert" className="text-sm text-destructive">
              {error}
            </p>
          )}
          <div className="flex justify-end">
            <Button disabled={!name.trim() || save.isPending} onClick={() => void submit()}>
              {save.isPending && <Loader2 className="mr-1 h-4 w-4 animate-spin" />}
              Salvar
            </Button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
