import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { t } from "@/i18n";
import { OmnichannelService } from "../services/omnichannel.service";

const REFRESH_MS = 10_000;
/** O servidor considera desconectado depois de 150 s sem sinal. */
const PRESENCE_MS = 60_000;

export function useMonitorSummary(enabled: boolean) {
  return useQuery({
    queryKey: ["omnichannel", "monitor", "summary"],
    queryFn: () => OmnichannelService.monitorSummary(),
    enabled,
    refetchInterval: REFRESH_MS,
  });
}

export function useMonitorBoard(enabled: boolean) {
  return useQuery({
    queryKey: ["omnichannel", "monitor", "board"],
    queryFn: () => OmnichannelService.monitorBoard(),
    enabled,
    refetchInterval: REFRESH_MS,
  });
}

export function useMonitorArrivals(enabled: boolean) {
  return useQuery({
    queryKey: ["omnichannel", "monitor", "arrivals"],
    queryFn: () => OmnichannelService.monitorArrivals(),
    enabled,
    refetchInterval: REFRESH_MS,
  });
}

const PRESENCE_KEY = ["omnichannel", "presence"];

/** Enquanto montado, mantém a pessoa como conectada, mesmo com a aba em segundo plano. */
export function usePresence(enabled = true) {
  return useQuery({
    queryKey: PRESENCE_KEY,
    queryFn: () => OmnichannelService.presence(),
    enabled,
    retry: false,
    refetchInterval: PRESENCE_MS,
    refetchIntervalInBackground: true,
  });
}

export function useSetPaused() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (paused: boolean) => OmnichannelService.presence(paused),
    onSuccess: (data) => {
      queryClient.setQueryData(PRESENCE_KEY, data);
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "monitor"] });
    },
    onError: () => {
      toast.error(t("live.pauseError"));
    },
  });
}
