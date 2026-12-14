"use client";

import { useMemo, useState } from "react";
import { AlertTriangle, MessageSquareOff, Plus, Settings2, Trash2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { EmptyState } from "@/components/common/EmptyState";
import { ErrorCard } from "@/components/common/ErrorCard";
import { PageTitle } from "@/components/common/PageTitle";
import { SkeletonTable } from "@/components/feedback/SkeletonTable";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useAgentsOverview } from "@/features/automation/agents/hooks/useAgents";
import { useFlows } from "@/features/communication/omnichannel/hooks/useFlows";
import {
  useChannels,
  useDeleteChannel,
  useOmnichannelPermissions,
} from "@/features/communication/omnichannel/hooks/useOmnichannel";
import { ChannelStatusBadge } from "@/features/communication/omnichannel/components/ChannelStatusBadge";
import {
  CHANNEL_PROVIDER_LABELS,
  type Channel,
} from "@/features/communication/omnichannel/types/omnichannel.types";
import { AddChannelDialog } from "@/features/connections/components/AddChannelDialog";
import { ChannelProviderLogo } from "@/features/connections/components/ChannelLogos";
import { channelAttention } from "@/features/connections/utils/channelAttention";

/** Conexões › Canais: números e contas ativos, com o que precisa de atenção. */
export default function ConnectionsChannelsPage() {
  const { data: channels, isLoading, error, refetch } = useChannels();
  const deleteChannel = useDeleteChannel();
  const { canCreate, canUpdate, canDelete } = useOmnichannelPermissions();
  const { can } = useAuthorization();
  const { data: agentsOverview } = useAgentsOverview(can("ai:agent-config"));
  const { data: flows } = useFlows();

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<Channel | null>(null);
  const [toDelete, setToDelete] = useState<Channel | null>(null);

  const visible = useMemo(
    () => (channels ?? []).filter((channel) => channel.provider !== "FAKE"),
    [channels],
  );
  const needAttention = visible.filter((channel) => channelAttention(channel));
  const agentOf = (channelId: string) =>
    agentsOverview?.channels.find((c) => c.id === channelId)?.agentProfileId ?? null;
  const agentName = (id: string | null) =>
    agentsOverview?.agents.find((agent) => agent.id === id)?.name;
  const flowName = (id?: string | null) => flows?.find((flow) => flow.id === id)?.name;

  const openCreate = () => {
    setEditing(null);
    setDialogOpen(true);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
        <div className="space-y-1">
          <PageTitle>Canais</PageTitle>
          <p className="text-sm text-muted-foreground">
            Números de WhatsApp, Instagram e e-mails que atendem em Conversas.
          </p>
        </div>
        {canCreate && (
          <Button onClick={openCreate}>
            <Plus className="mr-1 h-4 w-4" /> Adicionar canal
          </Button>
        )}
      </div>

      {needAttention.length > 0 && (
        <Card className="border-amber-300 bg-amber-50/60 dark:bg-amber-950/20">
          <CardContent className="space-y-2 p-4">
            <p className="flex items-center gap-2 font-medium text-amber-900 dark:text-amber-200">
              <AlertTriangle className="h-4 w-4" />
              {needAttention.length === 1
                ? "1 canal precisa de atenção"
                : `${needAttention.length} canais precisam de atenção`}
            </p>
            <ul className="space-y-1 text-sm text-amber-900 dark:text-amber-200">
              {needAttention.map((channel) => (
                <li key={channel.id} className="flex flex-wrap items-center gap-2">
                  <span className="font-medium">{channel.name}:</span>
                  <span>{channelAttention(channel)}</span>
                  {canUpdate && (
                    <Button
                      variant="link"
                      size="sm"
                      className="h-auto p-0"
                      onClick={() => {
                        setEditing(channel);
                        setDialogOpen(true);
                      }}
                    >
                      Resolver
                    </Button>
                  )}
                </li>
              ))}
            </ul>
          </CardContent>
        </Card>
      )}

      {isLoading ? (
        <SkeletonTable rows={4} columns={3} />
      ) : error ? (
        <ErrorCard message={error.message} onRetry={() => refetch()} />
      ) : visible.length === 0 ? (
        <Card>
          <CardContent className="p-0">
            <EmptyState
              icon={<MessageSquareOff className="h-8 w-8" />}
              title="Nenhum canal conectado"
              description="Adicione um WhatsApp, Instagram ou e-mail para começar a atender."
            />
          </CardContent>
        </Card>
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {visible.map((channel) => {
            const agent = agentName(agentOf(channel.id));
            const flow = flowName(channel.botFlowId);
            return (
              <Card key={channel.id} data-testid="channel-card">
                <CardContent className="space-y-3 p-4">
                  <div className="flex items-start gap-3">
                    <ChannelProviderLogo provider={channel.provider} className="h-9 w-9" />
                    <div className="min-w-0 flex-1">
                      <p className="truncate font-medium">{channel.name}</p>
                      <p className="truncate text-xs text-muted-foreground">
                        {CHANNEL_PROVIDER_LABELS[channel.provider]}
                        {channel.externalId ? ` · ${channel.externalId}` : ""}
                      </p>
                    </div>
                    <ChannelStatusBadge status={channel.status} />
                  </div>
                  <div className="flex flex-wrap gap-1.5 text-xs">
                    <Badge variant="secondary">Fluxo: {flow ?? "nenhum"}</Badge>
                    {agentsOverview && (
                      <Badge variant="secondary">Agente: {agent ?? "padrão"}</Badge>
                    )}
                    {channel.provider === "EVOLUTION" && (
                      <Badge variant="secondary">
                        {channel.ignoreGroups === false ? "Recebe grupos" : "Ignora grupos"}
                      </Badge>
                    )}
                    {channelAttention(channel) && (
                      <Badge variant="outline" className="border-amber-400 text-amber-700">
                        Precisa de atenção
                      </Badge>
                    )}
                  </div>
                  <div className="flex justify-end gap-2">
                    {canUpdate && (
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => {
                          setEditing(channel);
                          setDialogOpen(true);
                        }}
                      >
                        <Settings2 className="mr-1 h-4 w-4" /> Configurar
                      </Button>
                    )}
                    {canDelete && (
                      <Button
                        variant="outline"
                        size="sm"
                        className="text-destructive"
                        aria-label={`Excluir ${channel.name}`}
                        onClick={() => setToDelete(channel)}
                      >
                        <Trash2 className="h-4 w-4" />
                      </Button>
                    )}
                  </div>
                </CardContent>
              </Card>
            );
          })}
        </div>
      )}

      <AddChannelDialog
        // O formulário lê o canal ao ser montado: cada canal precisa do seu.
        key={dialogOpen ? (editing?.id ?? "new") : "closed"}
        open={dialogOpen}
        onOpenChange={setDialogOpen}
        channel={editing}
        agentProfileId={editing ? agentOf(editing.id) : null}
      />

      <ConfirmDialog
        open={!!toDelete}
        onOpenChange={(open) => !open && setToDelete(null)}
        title="Excluir canal"
        description={`Excluir o canal "${toDelete?.name}"? Essa ação não pode ser desfeita.`}
        confirmLabel="Excluir"
        variant="destructive"
        isLoading={deleteChannel.isPending}
        onConfirm={() => {
          if (toDelete) deleteChannel.mutate(toDelete.id);
          setToDelete(null);
        }}
      />
    </div>
  );
}
