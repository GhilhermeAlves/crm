"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import api from "@/lib/api";
import { Switch } from "@/components/ui/switch";
import { useCompanyId } from "@/features/identity/auth/hooks/useCompanyId";
import { useCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";

const key = (companyId: string | null) => ["catalog-assessment-items", companyId] as const;

/** Procedimento que, na agenda, sugere "Iniciar avaliação" em vez de "Registrar sessão". */
export function OpensAssessmentToggle({ itemId }: { itemId: string }) {
  const companyId = useCompanyId();
  const queryClient = useQueryClient();
  const { data: modules } = useCompanyModules(companyId);
  const enabled = Boolean(companyId && modules?.enabledModules.includes("TRICHOLOGY"));

  const items = useQuery({
    queryKey: key(companyId),
    queryFn: async () =>
      (await api.get<string[]>(`/companies/${companyId}/catalog/assessment-items`)).data,
    enabled,
  });

  const save = useMutation({
    mutationFn: async (value: boolean) =>
      (
        await api.put<string[]>(`/companies/${companyId}/catalog/${itemId}/opens-assessment`, {
          value,
        })
      ).data,
    onSuccess: (data) => {
      queryClient.setQueryData(key(companyId), data);
      toast.success("Opção salva");
    },
    onError: () => toast.error("Não foi possível salvar a opção"),
  });

  if (!enabled) return null;
  const checked = items.data?.includes(itemId) ?? false;

  return (
    <label className="flex items-center justify-between gap-3 rounded-md border p-3 text-sm">
      <span>
        <span className="font-medium">Abre avaliação tricológica</span>
        <span className="block text-xs text-muted-foreground">
          Na agenda, consultas com este procedimento sugerem iniciar a avaliação ou reavaliação.
        </span>
      </span>
      <Switch
        checked={checked}
        disabled={items.isLoading || save.isPending}
        onCheckedChange={(v) => save.mutate(v)}
        aria-label="Abre avaliação tricológica"
      />
    </label>
  );
}
