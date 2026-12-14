import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { IntegrationsService } from "../services/integrations.service";
import type {
  ConnectionRequest,
  InboundWebhookRequest,
  LogDirection,
} from "../types/integrations.types";

const KEYS = {
  inbound: ["integrations", "inbound"] as const,
  inboundOne: (id: string) => ["integrations", "inbound", id] as const,
  connections: ["integrations", "connections"] as const,
  logs: (direction?: LogDirection) => ["integrations", "logs", direction ?? "ALL"] as const,
};

export function apiError(error: unknown, fallback: string) {
  return (
    (error as { response?: { data?: { message?: string } } })?.response?.data?.message ??
    (error as Error)?.message ??
    fallback
  );
}

export function useInboundWebhooks(enabled = true) {
  return useQuery({ queryKey: KEYS.inbound, queryFn: IntegrationsService.listInbound, enabled });
}

/** Com {@code waitingSample}, confere a cada 3 s se a amostra chegou (sem recarregar a tela). */
export function useInboundWebhook(id: string, waitingSample: boolean) {
  return useQuery({
    queryKey: KEYS.inboundOne(id),
    queryFn: () => IntegrationsService.getInbound(id),
    refetchInterval: waitingSample ? 3000 : false,
  });
}

export function useSaveInbound() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, data }: { id?: string; data: InboundWebhookRequest }) =>
      id ? IntegrationsService.updateInbound(id, data) : IntegrationsService.createInbound(data),
    onSuccess: (saved) => {
      qc.invalidateQueries({ queryKey: KEYS.inbound });
      qc.setQueryData(KEYS.inboundOne(saved.id), saved);
      toast.success("Link salvo.");
    },
    onError: (e) => toast.error(apiError(e, "Não foi possível salvar o link.")),
  });
}

export function useRotateInbound() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => IntegrationsService.rotateInbound(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: KEYS.inbound });
      toast.success("Link novo gerado. O antigo parou de funcionar.");
    },
    onError: (e) => toast.error(apiError(e, "Não foi possível gerar o link.")),
  });
}

export function useDeleteInbound() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => IntegrationsService.deleteInbound(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: KEYS.inbound });
      toast.success("Link apagado.");
    },
    onError: (e) => toast.error(apiError(e, "Não foi possível apagar o link.")),
  });
}

export function useConnections(enabled = true) {
  return useQuery({
    queryKey: KEYS.connections,
    queryFn: IntegrationsService.listConnections,
    enabled,
  });
}

export function useSaveConnection() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, data }: { id?: string; data: ConnectionRequest }) =>
      IntegrationsService.saveConnection(data, id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: KEYS.connections });
      toast.success("Conexão salva.");
    },
    onError: (e) => toast.error(apiError(e, "Não foi possível salvar a conexão.")),
  });
}

export function useDeleteConnection() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => IntegrationsService.deleteConnection(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: KEYS.connections });
      toast.success("Conexão apagada.");
    },
    onError: (e) => toast.error(apiError(e, "Não foi possível apagar a conexão.")),
  });
}

export function useExecutionLogs(direction?: LogDirection, page = 0) {
  return useQuery({
    queryKey: [...KEYS.logs(direction), page],
    queryFn: () => IntegrationsService.logs(direction, page),
  });
}
