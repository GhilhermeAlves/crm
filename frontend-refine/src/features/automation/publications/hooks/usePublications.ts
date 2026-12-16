import { useMutation, useQuery } from "@tanstack/react-query";
import { useMutationDefaults } from "@/lib/query/mutation-utils";
import { PublicationService } from "../services/publication.service";
import type { UpsertPublicationRequest } from "../types/publication.types";

export function usePublications(
  companyId: string | null,
  params?: { status?: string; from?: string; to?: string; q?: string },
) {
  return useQuery({
    queryKey: ["publications", companyId, params],
    queryFn: () => PublicationService.list(companyId as string, params),
    enabled: !!companyId,
  });
}
export function usePublicationCounts(
  companyId: string | null,
  params?: { from?: string; to?: string },
) {
  return useQuery({
    queryKey: ["publications", companyId, "counts", params],
    queryFn: () => PublicationService.counts(companyId as string, params),
    enabled: !!companyId,
  });
}
export function usePublication(companyId: string | null, id: string) {
  return useQuery({
    queryKey: ["publications", companyId, id],
    queryFn: () => PublicationService.getById(companyId as string, id),
    enabled: !!companyId && !!id,
  });
}
export function useCreatePublication(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (data: UpsertPublicationRequest) =>
      PublicationService.create(companyId as string, data),
    onSuccess: onSuccess({
      successMessage: "Publicação salva",
      invalidateKeys: [["publications", companyId]],
    }),
    onError: onError({ errorMessage: "Erro ao salvar publicação" }),
  });
}
export function useUpdatePublication(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults<
    unknown,
    { id: string; data: UpsertPublicationRequest }
  >();
  return useMutation({
    mutationFn: ({ id, data }: { id: string; data: UpsertPublicationRequest }) =>
      PublicationService.update(companyId as string, id, data),
    onSuccess: onSuccess({
      successMessage: "Publicação atualizada",
      invalidateKeys: [["publications", companyId]],
    }),
    onError: onError({ errorMessage: "Erro ao atualizar publicação" }),
  });
}
export function useDeletePublication(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (id: string) => PublicationService.delete(companyId as string, id),
    onSuccess: onSuccess({
      successMessage: "Publicação excluída",
      invalidateKeys: [["publications", companyId]],
    }),
    onError: onError({ errorMessage: "Erro ao excluir publicação" }),
  });
}
export function usePublishNow(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (id: string) => PublicationService.publishNow(companyId as string, id),
    onSuccess: onSuccess({
      successMessage: "Publicação enviada",
      invalidateKeys: [["publications", companyId]],
    }),
    onError: onError({ errorMessage: "Erro ao publicar" }),
  });
}
