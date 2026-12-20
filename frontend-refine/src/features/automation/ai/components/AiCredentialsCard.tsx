"use client";

import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ExternalLink, KeyRound, Loader2, Trash2 } from "lucide-react";
import { toast } from "sonner";
import api from "@/lib/api";
import { AI_MODELS_KEY } from "@/features/automation/ai/hooks/useAiModels";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { Switch } from "@/components/ui/switch";

export type AiKeySource = "COMPANY" | "PLATFORM" | "NONE";

export type AiCredentialStatus = {
  hasOwnKey: boolean;
  keyHint: string | null;
  validatedAt: string | null;
  platformKeyAllowed: boolean;
  source: AiKeySource;
  canManagePlatformAccess: boolean;
};

const KEY = ["ai", "credentials"] as const;

export const AiCredentialsService = {
  async get(): Promise<AiCredentialStatus> {
    return (await api.get<AiCredentialStatus>("/ai/credentials")).data;
  },
  async save(apiKey: string): Promise<AiCredentialStatus> {
    return (await api.put<AiCredentialStatus>("/ai/credentials", { apiKey })).data;
  },
  async remove(): Promise<AiCredentialStatus> {
    return (await api.delete<AiCredentialStatus>("/ai/credentials")).data;
  },
  async setPlatformAccess(allowed: boolean): Promise<AiCredentialStatus> {
    return (await api.put<AiCredentialStatus>("/ai/credentials/platform-access", { allowed })).data;
  },
};

function errorMessage(error: unknown): string {
  const data = (error as { response?: { data?: { message?: string } } })?.response?.data;
  return data?.message ?? "Não foi possível concluir. Tente novamente.";
}

const SOURCE_TEXT: Record<AiKeySource, { label: string; tone: string }> = {
  COMPANY: { label: "Usando a chave da empresa", tone: "text-emerald-700" },
  PLATFORM: { label: "Usando a chave da plataforma", tone: "text-sky-700" },
  NONE: { label: "IA desligada: falta a chave", tone: "text-destructive" },
};

/**
 * Chave da OpenAI da empresa. A chave é testada antes de salvar e nunca volta
 * para o navegador (só os 4 últimos caracteres). O dono do CRM (SUPER_ADMIN)
 * pode liberar a empresa para usar a chave da plataforma.
 */
export function AiCredentialsCard() {
  const queryClient = useQueryClient();
  const { data, isLoading } = useQuery({
    queryKey: KEY,
    queryFn: () => AiCredentialsService.get(),
  });
  const [apiKey, setApiKey] = useState("");

  const onDone = (status: AiCredentialStatus) => {
    queryClient.setQueryData(KEY, status);
    // Chave nova ou removida: a lista de modelos do combobox muda junto.
    void queryClient.invalidateQueries({ queryKey: AI_MODELS_KEY });
  };
  const onError = (e: unknown) => {
    toast.error(errorMessage(e));
  };
  const save = useMutation({
    mutationFn: (key: string) => AiCredentialsService.save(key),
    onSuccess: (s) => {
      onDone(s);
      setApiKey("");
      toast.success("Chave testada e salva.");
    },
    onError,
  });
  const remove = useMutation({
    mutationFn: () => AiCredentialsService.remove(),
    onSuccess: (s) => {
      onDone(s);
      toast.success("Chave removida.");
    },
    onError,
  });
  const access = useMutation({
    mutationFn: (allowed: boolean) => AiCredentialsService.setPlatformAccess(allowed),
    onSuccess: onDone,
    onError,
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <KeyRound className="h-4 w-4 text-primary" />
          Chave da OpenAI
        </CardTitle>
        <CardDescription>
          O Léo e os agentes de IA usam a conta da OpenAI da empresa. O consumo é cobrado pela
          OpenAI direto nessa conta.
        </CardDescription>
      </CardHeader>
      <CardContent className="space-y-4">
        {isLoading || !data ? (
          <Skeleton className="h-24 w-full" />
        ) : (
          <>
            <p className={`text-sm font-medium ${SOURCE_TEXT[data.source].tone}`}>
              {SOURCE_TEXT[data.source].label}
            </p>

            {data.hasOwnKey && (
              <div className="flex items-center gap-2 rounded-md border p-3 text-sm">
                <Badge variant="secondary" className="font-mono">
                  {data.keyHint}
                </Badge>
                <span className="flex-1 text-xs text-muted-foreground">
                  {data.validatedAt
                    ? `Testada em ${new Date(data.validatedAt).toLocaleString("pt-BR")}`
                    : ""}
                </span>
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  disabled={remove.isPending}
                  onClick={() => remove.mutate()}
                >
                  <Trash2 className="mr-1 h-4 w-4" />
                  Remover
                </Button>
              </div>
            )}

            <form
              className="space-y-2"
              onSubmit={(e) => {
                e.preventDefault();
                if (apiKey.trim()) save.mutate(apiKey.trim());
              }}
            >
              <Label htmlFor="openai-key">
                {data.hasOwnKey ? "Trocar a chave" : "Colar a chave (começa com sk-)"}
              </Label>
              <div className="flex gap-2">
                <Input
                  id="openai-key"
                  type="password"
                  autoComplete="off"
                  placeholder="sk-..."
                  value={apiKey}
                  onChange={(e) => setApiKey(e.target.value)}
                />
                <Button type="submit" disabled={!apiKey.trim() || save.isPending}>
                  {save.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
                  Testar e salvar
                </Button>
              </div>
              <a
                href="https://platform.openai.com/api-keys"
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1 text-xs text-primary hover:underline"
              >
                Criar uma chave na OpenAI
                <ExternalLink className="h-3 w-3" />
              </a>
            </form>

            {data.canManagePlatformAccess && (
              <div className="flex items-start justify-between gap-4 rounded-md bg-muted p-3">
                <div>
                  <p className="text-sm font-medium">Usar a chave da plataforma</p>
                  <p className="text-xs text-muted-foreground">
                    Só você vê isto. Sem chave própria, esta empresa usa a sua chave (e o seu saldo
                    na OpenAI).
                  </p>
                </div>
                <Switch
                  aria-label="Usar a chave da plataforma"
                  checked={data.platformKeyAllowed}
                  disabled={access.isPending}
                  onCheckedChange={(v) => access.mutate(v)}
                />
              </div>
            )}
          </>
        )}
      </CardContent>
    </Card>
  );
}

/** Aviso para telas de IA: a empresa está sem chave e os agentes não respondem. */
export function AiKeyMissingBanner({ href }: { href: string }) {
  const { data } = useQuery({ queryKey: KEY, queryFn: () => AiCredentialsService.get() });
  if (data?.source !== "NONE") return null;
  return (
    <div className="flex items-center gap-3 rounded-lg border border-destructive/40 bg-destructive/5 p-3 text-sm">
      <KeyRound className="h-4 w-4 text-destructive" />
      <span className="flex-1">
        Os agentes de IA estão sem chave da OpenAI e não vão responder ninguém.
      </span>
      <Button size="sm" variant="outline" asChild>
        <a href={href}>Cadastrar a chave</a>
      </Button>
    </div>
  );
}
