"use client";

import { useEffect, useState } from "react";
import { AlertTriangle, Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { AssistantIcon, type AssistantBrand } from "@/components/brand/AssistantIcons";
import { PageTitle } from "@/components/common/PageTitle";
import { CopyField } from "@/features/connections/components/integrations/CopyField";
import { useMcpSettings, useSaveMcp } from "@/features/connections/hooks/usePlatform";
import { mcpUrl } from "@/features/connections/services/platform.service";
import type { McpTool } from "@/features/connections/types/platform.types";

const ASSISTANTS: { brand: AssistantBrand; label: string }[] = [
  { brand: "claude", label: "Claude" },
  { brand: "chatgpt", label: "ChatGPT" },
  { brand: "gemini", label: "Gemini" },
];

const groupOf = (tool: McpTool) => tool.group ?? "Outras";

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
  const groups = Array.from(new Set((data?.availableTools ?? []).map(groupOf)));

  if (isLoading || !data) return <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />;

  return (
    <div className="w-full space-y-6">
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
            <TabsList className="grid h-auto w-full grid-cols-1 gap-2 bg-transparent p-0 sm:grid-cols-3">
              {ASSISTANTS.map(({ brand, label }) => (
                <TabsTrigger
                  key={brand}
                  value={brand}
                  className="h-12 gap-2 border bg-background text-sm data-[state=active]:border-primary data-[state=active]:ring-1 data-[state=active]:ring-primary"
                >
                  <AssistantIcon brand={brand} className="h-5 w-5 shrink-0" />
                  {label}
                </TabsTrigger>
              ))}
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
          <CardTitle className="text-base">O que o assistente pode consultar</CardTitle>
        </CardHeader>
        <CardContent className="space-y-2">
          <p className="text-xs text-muted-foreground">
            O assistente só consulta, nunca altera nada. Quem conecta vê apenas o que a chave ou o
            usuário já pode ver no CRM.
          </p>
          <div className="grid gap-x-8 gap-y-4 md:grid-cols-2 xl:grid-cols-3">
            {groups.map((group) => (
              <section key={group} className="space-y-2 pt-2">
                <h3 className="text-sm font-semibold">{group}</h3>
                {data.availableTools
                  .filter((t) => groupOf(t) === group)
                  .map((t) => (
                    <label key={t.name} className="flex items-start gap-2 text-sm">
                      <Checkbox
                        checked={tools.includes(t.name)}
                        onCheckedChange={() =>
                          setTools(
                            tools.includes(t.name)
                              ? tools.filter((x) => x !== t.name)
                              : [...tools, t.name],
                          )
                        }
                      />
                      <span>
                        {t.title ?? t.name}
                        <span className="block text-xs text-muted-foreground">{t.description}</span>
                      </span>
                    </label>
                  ))}
              </section>
            ))}
          </div>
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
