"use client";

import { useEffect, useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import api from "@/lib/api";
import { companyMailKey, useCompanyMailSettings } from "./useCompanyMailSettings";

/**
 * Nome que aparece como remetente nos convites, formulários e redefinições de senha.
 * Regrava a conta de envio com os mesmos dados; senha em branco mantém a atual.
 */
export function SenderNameCard({ companyId }: { companyId: string }) {
  const queryClient = useQueryClient();
  const { data } = useCompanyMailSettings(companyId);
  const [name, setName] = useState("");

  useEffect(() => {
    setName(data?.senderName ?? "");
  }, [data?.senderName]);

  const save = useMutation({
    mutationFn: async () =>
      api.put(`/companies/${companyId}/mail-settings`, {
        email: data?.email,
        senderName: name.trim() || null,
        host: data?.host,
        port: data?.port,
        password: null,
      }),
    onSuccess: () => {
      toast.success("Nome do remetente salvo.");
      void queryClient.invalidateQueries({ queryKey: companyMailKey(companyId) });
    },
    onError: (error) =>
      toast.error(
        (error as { response?: { data?: { message?: string } } })?.response?.data?.message ??
          "Não foi possível salvar o nome do remetente",
      ),
  });

  if (!data?.configured || !data.email) return null;
  const changed = name.trim() !== (data.senderName ?? "");

  return (
    <Card>
      <CardHeader>
        <CardTitle>Nome do remetente</CardTitle>
        <CardDescription>
          Aparece como quem enviou os convites e formulários. Em branco, vai o nome da empresa.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form
          className="flex flex-col gap-2 sm:flex-row sm:items-end"
          onSubmit={(e) => {
            e.preventDefault();
            save.mutate();
          }}
        >
          <div className="flex-1 space-y-1.5">
            <Label htmlFor="sender-name">Nome</Label>
            <Input
              id="sender-name"
              value={name}
              maxLength={255}
              placeholder="Ex.: Clínica Sorriso"
              onChange={(e) => setName(e.target.value)}
            />
          </div>
          <Button type="submit" disabled={!changed || save.isPending}>
            {save.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
            Salvar
          </Button>
        </form>
      </CardContent>
    </Card>
  );
}
