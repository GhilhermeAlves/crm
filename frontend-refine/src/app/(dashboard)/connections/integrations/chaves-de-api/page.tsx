"use client";

import { useState } from "react";
import { Loader2, Plus } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { PageTitle } from "@/components/common/PageTitle";
import { CopyField } from "@/features/connections/components/integrations/CopyField";
import { apiError } from "@/features/connections/hooks/useIntegrations";
import {
  useApiKeys,
  useApiPackages,
  useCreateApiKey,
  useRevokeApiKey,
} from "@/features/connections/hooks/usePlatform";
import { apiBaseUrl } from "@/features/connections/services/platform.service";
import type { ApiKey } from "@/features/connections/types/platform.types";

const date = (v: string | null) => (v ? new Date(v).toLocaleString("pt-BR") : "—");

/** Integrações › Chaves de API: acesso de outros sistemas com Bearer dx_live_... */
export default function ApiKeysPage() {
  const { data = [] } = useApiKeys();
  const { data: packages = [] } = useApiPackages();
  const create = useCreateApiKey();
  const revoke = useRevokeApiKey();
  const [open, setOpen] = useState(false);
  const [name, setName] = useState("");
  const [chosen, setChosen] = useState<string[]>([]);
  const [created, setCreated] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [toRevoke, setToRevoke] = useState<ApiKey | null>(null);
  const label = (key: string) => packages.find((p) => p.key === key)?.label ?? key;

  const close = () => {
    setOpen(false);
    setName("");
    setChosen([]);
    setCreated(null);
    setError(null);
  };

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex items-center justify-between gap-2">
        <PageTitle>Chaves de API</PageTitle>
        <Button onClick={() => setOpen(true)}>
          <Plus className="mr-1 h-4 w-4" /> Criar chave
        </Button>
      </div>
      <Card>
        <CardHeader>
          <CardTitle className="text-base">Endereço da API</CardTitle>
        </CardHeader>
        <CardContent className="space-y-2">
          <CopyField value={apiBaseUrl()} label="endereço da API" />
          <p className="text-xs text-muted-foreground">
            Envie <code>Authorization: Bearer dx_live_…</code>. A chave age em nome de quem a criou,
            só com as permissões dos pacotes escolhidos.
          </p>
        </CardContent>
      </Card>

      {data.length === 0 ? (
        <p className="text-sm text-muted-foreground">Nenhuma chave criada.</p>
      ) : (
        <Card>
          <CardContent className="divide-y p-0">
            {data.map((k) => (
              <div key={k.id} className="flex flex-wrap items-center gap-2 p-3">
                <span className="font-medium">{k.name}</span>
                <span className="font-mono text-xs text-muted-foreground">{k.keyPrefix}…</span>
                {k.packages.map((p) => (
                  <Badge key={p} variant="outline">
                    {label(p)}
                  </Badge>
                ))}
                <span className="flex-1 text-right text-xs text-muted-foreground">
                  Último uso: {date(k.lastUsedAt)}
                </span>
                {k.revokedAt ? (
                  <Badge variant="outline">Revogada</Badge>
                ) : (
                  <Button size="sm" variant="outline" onClick={() => setToRevoke(k)}>
                    Revogar
                  </Button>
                )}
              </div>
            ))}
          </CardContent>
        </Card>
      )}

      <Dialog open={open} onOpenChange={(o) => (o ? setOpen(true) : close())}>
        <DialogContent className="sm:max-w-lg">
          <DialogHeader>
            <DialogTitle>{created ? "Chave criada" : "Criar chave"}</DialogTitle>
          </DialogHeader>
          {created ? (
            <div className="space-y-3">
              <p className="text-sm text-muted-foreground">
                Copie agora: por segurança, a chave inteira não aparece de novo.
              </p>
              <CopyField value={created} label="chave" />
              <div className="flex justify-end">
                <Button onClick={close}>Pronto</Button>
              </div>
            </div>
          ) : (
            <div className="space-y-3">
              <div className="space-y-1.5">
                <Label htmlFor="key-name">Nome</Label>
                <Input
                  id="key-name"
                  maxLength={120}
                  placeholder="Ex.: ERP da loja"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                />
              </div>
              <Label>Pacotes de permissão</Label>
              {packages.map((p) => (
                <label key={p.key} className="flex items-start gap-2 text-sm">
                  <Checkbox
                    checked={chosen.includes(p.key)}
                    onCheckedChange={() =>
                      setChosen(
                        chosen.includes(p.key)
                          ? chosen.filter((c) => c !== p.key)
                          : [...chosen, p.key],
                      )
                    }
                  />
                  <span>
                    {p.label}
                    <span className="block text-xs text-muted-foreground">
                      {p.permissions.join(", ")}
                    </span>
                  </span>
                </label>
              ))}
              {error && (
                <p role="alert" className="text-sm text-destructive">
                  {error}
                </p>
              )}
              <div className="flex justify-end">
                <Button
                  disabled={!name.trim() || chosen.length === 0 || create.isPending}
                  onClick={async () => {
                    setError(null);
                    try {
                      const r = await create.mutateAsync({ name: name.trim(), packages: chosen });
                      setCreated(r.key);
                    } catch (e) {
                      setError(apiError(e, "Não foi possível criar a chave."));
                    }
                  }}
                >
                  {create.isPending && <Loader2 className="mr-1 h-4 w-4 animate-spin" />}
                  Criar chave
                </Button>
              </div>
            </div>
          )}
        </DialogContent>
      </Dialog>
      <ConfirmDialog
        open={!!toRevoke}
        onOpenChange={(o) => !o && setToRevoke(null)}
        title="Revogar chave"
        description={`Revogar "${toRevoke?.name}"? Os sistemas que a usam perdem o acesso na hora.`}
        confirmLabel="Revogar"
        variant="destructive"
        onConfirm={() => {
          if (toRevoke) revoke.mutate(toRevoke.id);
          setToRevoke(null);
        }}
      />
    </div>
  );
}
