import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { describeManagementError } from "@/features/identity/lib/management-errors";
import { CompanyInvitationService } from "./service";
import type { CreateCompanyInvitationRequest } from "./types";

const KEY = ["company-invitations"];

function showError(error: unknown) {
  toast.error(describeManagementError(error).message);
}

/** Convites de criação de empresa enviados pelo SUPER_ADMIN. */
export function useCompanyInvitations(enabled: boolean) {
  return useQuery({
    queryKey: KEY,
    queryFn: () => CompanyInvitationService.list(),
    enabled,
    staleTime: 0,
  });
}

/** Mostra o envio por WhatsApp no convite só quando há canal conectado. */
export function useInvitationWhatsAppAvailable(enabled: boolean) {
  return useQuery({
    queryKey: [...KEY, "whatsapp-available"],
    queryFn: () => CompanyInvitationService.whatsAppAvailable(),
    enabled,
    staleTime: 60_000,
  });
}

export function useCreateCompanyInvitation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data: CreateCompanyInvitationRequest) => CompanyInvitationService.create(data),
    onSuccess: (link) => {
      queryClient.invalidateQueries({ queryKey: KEY });
      toast.success("Convite de empresa criado");
      if (link.whatsAppSent === true) toast.success("Link enviado pelo WhatsApp da empresa");
      if (link.whatsAppSent === false) {
        toast.warning("O WhatsApp não saiu: a empresa está sem WhatsApp conectado");
      }
    },
    onError: showError,
  });
}

export function useRevokeCompanyInvitation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => CompanyInvitationService.revoke(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: KEY });
      toast.success("Convite revogado");
    },
    onError: showError,
  });
}

export function useDeleteCompanyInvitation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => CompanyInvitationService.remove(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: KEY });
      toast.success("Convite excluído");
    },
    onError: showError,
  });
}

export function useRegenerateCompanyInvitation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, send }: { id: string; send: boolean }) =>
      CompanyInvitationService.regenerate(id, send),
    onSuccess: (_data, { send }) => {
      queryClient.invalidateQueries({ queryKey: KEY });
      if (send) toast.success("Novo link enviado por e-mail");
    },
    onError: showError,
  });
}
