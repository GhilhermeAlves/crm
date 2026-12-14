"use client";

import { useEffect, useState } from "react";
import { AlertTriangle, Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { PageTitle } from "@/components/common/PageTitle";
import { CopyField } from "@/features/connections/components/integrations/CopyField";
import { useMcpSettings, useSaveMcp } from "@/features/connections/hooks/usePlatform";
import { mcpUrl } from "@/features/connections/services/platform.service";

/** Integrações › MCP: ligar o servidor e escolher as ferramentas de leitura expostas. */
export default function McpPage() {
  const { data, isLoading } = useMcpSettings();
  const save = useSaveMcp();
  const [enabled, setEnabled] = useState(false);
  const [tools, setTools] = useState<string[]>([]);
  useEffect(() => {
    if (data) {
      setEnabled(data.enabled);
      setTools(data.enabledTools);
    }
  }, [data]);
  const url = mcpUrl();

  if (isLoading || !data) return <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />;

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <PageTitle>Servidor MCP</PageTitle>
      <Card>
        <CardContent className="space-y-3 pt-6">
          <div className="flex items-center justify-between gap-4">
            <Label htmlFor="mcp-on">Ligar o servidor MCP</Label>
            <Switch id="mcp-on" checked={enabled} onCheckedChange={setEnabled} />
          </div>
          {!enabled && (
            <p
              role="alert"
              className="flex items-center gap-2 rounded-md border border-amber-300 bg-amber-50 p-2 text-sm text-amber-900"
            >
              <AlertTriangle className="h-4 w-4" /> Desligado: os assistentes recebem 503 ao
              conectar.
            </p>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="text-base">Como conectar</CardTitle>
        </CardHeader>
        <CardContent className="space-y-3">
          <CopyField value={url} label="endereço do MCP" />
          <p className="text-xs text-muted-foreground">
            Autentique com uma chave <code>dx_live_…</code> que tenha o pacote &quot;Servidor
            MCP&quot; e os pacotes dos dados que a ferramenta lê.
          </p>
          <Tabs defaultValue="claude">
            <TabsList>
              <TabsTrigger value="claude">Claude</TabsTrigger>
              <TabsTrigger value="chatgpt">ChatGPT</TabsTrigger>
              <TabsTrigger value="gemini">Gemini</TabsTrigger>
            </TabsList>
            <TabsContent value="claude" className="space-y-2 pt-3">
              <p className="text-sm">No Claude Code:</p>
              <CopyField
                multiline
                label="comando do Claude"
                value={`claude mcp add --transport http crm ${url} --header "Authorization: Bearer dx_live_SUA_CHAVE"`}
              />
              <p className="text-sm">Depois, dentro do Claude Code, confira com:</p>
              <CopyField value="/mcp" label="comando /mcp" />
            </TabsContent>
            <TabsContent value="chatgpt" className="space-y-2 pt-3">
              <p className="text-sm">
                Em Configurações › Conectores › Adicionar, informe o endereço e o cabeçalho
                Authorization com a chave.
              </p>
              <CopyField value={url} label="endereço para o ChatGPT" />
            </TabsContent>
            <TabsContent value="gemini" className="space-y-2 pt-3">
              <p className="text-sm">No Gemini CLI (settings.json, em mcpServers):</p>
              <CopyField
                multiline
                label="configuração do Gemini"
                value={JSON.stringify(
                  {
                    crm: { httpUrl: url, headers: { Authorization: "Bearer dx_live_SUA_CHAVE" } },
                  },
                  null,
                  2,
                )}
              />
            </TabsContent>
          </Tabs>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="text-base">Ferramentas habilitadas</CardTitle>
        </CardHeader>
        <CardContent className="space-y-2">
          <p className="text-xs text-muted-foreground">
            Só ferramentas de leitura. Cada uma ainda exige a permissão indicada em quem conecta.
          </p>
          {data.availableTools.map((t) => (
            <label key={t.name} className="flex items-start gap-2 text-sm">
              <Checkbox
                checked={tools.includes(t.name)}
                onCheckedChange={() =>
                  setTools(
                    tools.includes(t.name) ? tools.filter((x) => x !== t.name) : [...tools, t.name],
                  )
                }
              />
              <span>
                <span className="font-mono">{t.name}</span>{" "}
                <span className="text-xs text-muted-foreground">({t.permission})</span>
                <span className="block text-xs text-muted-foreground">{t.description}</span>
              </span>
            </label>
          ))}
        </CardContent>
      </Card>

      <div className="flex justify-end">
        <Button disabled={save.isPending} onClick={() => save.mutate({ enabled, tools })}>
          {save.isPending && <Loader2 className="mr-1 h-4 w-4 animate-spin" />}
          Salvar
        </Button>
      </div>
    </div>
  );
}
