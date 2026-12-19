import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { PlatformService } from "../services/platform.service";
import type { OutboundWebhookRequest } from "../types/platform.types";

const KEYS = {
  catalog: ["integrations", "outbound", "catalog"] as const,
  webhooks: ["integrations", "outbound"] as const,
  packages: ["integrations", "api-keys", "packages"] as const,
  keys: ["integrations", "api-keys"] as const,
  mcp: ["integrations", "mcp"] as const,
};

export function useEventCatalog() {
  return useQuery({
    queryKey: KEYS.catalog,
    queryFn: PlatformService.catalog,
    staleTime: Infinity,
  });
}

export function useOutboundWebhooks() {
  return useQuery({ queryKey: KEYS.webhooks, queryFn: PlatformService.listWebhooks });
}

export function useSaveOutboundWebhook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, data }: { id?: string; data: OutboundWebhookRequest }) =>
      PlatformService.saveWebhook(id, data),
    onSuccess: () => qc.invalidateQueries({ queryKey: KEYS.webhooks }),
  });
}

export function useRotateWebhookSecret() {
  return useMutation({ mutationFn: (id: string) => PlatformService.rotateWebhookSecret(id) });
}

export function useDeleteOutboundWebhook() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => PlatformService.deleteWebhook(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: KEYS.webhooks }),
  });
}

export function useApiPackages() {
  return useQuery({
    queryKey: KEYS.packages,
    queryFn: PlatformService.packages,
    staleTime: Infinity,
  });
}

export function useApiKeys() {
  return useQuery({ queryKey: KEYS.keys, queryFn: PlatformService.listKeys });
}

export function useCreateApiKey() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ name, packages }: { name: string; packages: string[] }) =>
      PlatformService.createKey(name, packages),
    onSuccess: () => qc.invalidateQueries({ queryKey: KEYS.keys }),
  });
}

export function useRevokeApiKey() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => PlatformService.revokeKey(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: KEYS.keys }),
  });
}

export function useMcpSettings() {
  return useQuery({ queryKey: KEYS.mcp, queryFn: PlatformService.mcp });
}

export function useSaveMcp() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ enabled, tools }: { enabled: boolean; tools: string[] }) =>
      PlatformService.saveMcp(enabled, tools),
    onSuccess: (data) => {
      qc.setQueryData(KEYS.mcp, data);
      toast.success("Servidor MCP salvo.");
    },
    onError: (error) =>
      toast.error(
        (error as { response?: { data?: { message?: string } } })?.response?.data?.message ??
          "Não foi possível salvar o servidor MCP.",
      ),
  });
}
