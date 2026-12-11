import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { t } from "@/i18n";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { OmnichannelService } from "../services/omnichannel.service";
import type { StartConversationRequest, TemplateChoice } from "../types/omnichannel.types";

const KEY = ["omnichannel", "templates"];
const SYNC_POLL_MS = 3000;

/** Modelos aprovados do canal. */
export function useApprovedTemplates(channelId: string | null) {
  const companyId = useAuth().user?.companyId;
  return useQuery({
    queryKey: [...KEY, channelId, "approved"],
    queryFn: () => OmnichannelService.listTemplates(companyId!, channelId!),
    enabled: !!companyId && !!channelId,
    staleTime: 60_000,
  });
}

/** Situação da atualização; enquanto ela não termina, consulta de novo. */
export function useTemplateSync(channelId: string) {
  const companyId = useAuth().user?.companyId;
  return useQuery({
    queryKey: [...KEY, channelId, "sync"],
    queryFn: () => OmnichannelService.templateSync(companyId!, channelId),
    enabled: !!companyId,
    refetchInterval: (query) => (query.state.data?.state === "REQUESTED" ? SYNC_POLL_MS : false),
  });
}

export function useRequestTemplateSync(channelId: string) {
  const companyId = useAuth().user?.companyId;
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => OmnichannelService.requestTemplateSync(companyId!, channelId),
    onSuccess: (status) => queryClient.setQueryData([...KEY, channelId, "sync"], status),
    onError: (error: Error) => {
      toast.error(error.message || t("template.syncError"));
    },
  });
}

export function useSendTemplate(conversationId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (choice: TemplateChoice) => OmnichannelService.sendTemplate(conversationId, choice),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversation", conversationId] });
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversations"] });
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.send.error"));
    },
  });
}

export function useStartConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (request: StartConversationRequest) =>
      OmnichannelService.startConversation(request),
    onSuccess: ({ conversationId }) => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversation", conversationId] });
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversations"] });
    },
    onError: (error: Error) => {
      toast.error(error.message || t("start.error"));
    },
  });
}
