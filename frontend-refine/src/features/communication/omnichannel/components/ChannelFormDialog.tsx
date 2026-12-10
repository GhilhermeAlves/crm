"use client";

import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from "@/components/ui/form";
import { Switch } from "@/components/ui/switch";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { t } from "@/i18n";
import { readWabaId, writeWabaId } from "../utils/templates";
import {
  CHANNEL_PROVIDER_LABELS,
  CHANNEL_STATUS_LABELS,
  type Channel,
  type ChannelProvider,
  type ChannelStatus,
} from "../types/omnichannel.types";

const channelSchema = z.object({
  name: z.string().min(1, "Nome é obrigatório").max(120),
  type: z.enum(["WHATSAPP", "INSTAGRAM"] as const),
  provider: z.enum(["EVOLUTION", "META_CLOUD", "META_INSTAGRAM", "FAKE"] as const),
  externalId: z.string().max(120).optional(),
  config: z.string().max(4000).optional(),
  secretsRef: z.string().max(200).optional(),
  ignoreGroups: z.boolean(),
  wabaId: z
    .string()
    .trim()
    .regex(/^\d{5,30}$/, t("channel.wabaInvalid"))
    .or(z.literal("")),
  status: z.enum(["ACTIVE", "INACTIVE", "ERROR"] as const).optional(),
});

type FormValues = z.infer<typeof channelSchema>;
type SubmitValues = Omit<FormValues, "wabaId">;

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  channel?: Channel | null;
  isLoading?: boolean;
  onSubmit: (values: SubmitValues) => void;
};

export function ChannelFormDialog({ open, onOpenChange, channel, isLoading, onSubmit }: Props) {
  const form = useForm<FormValues>({
    resolver: zodResolver(channelSchema),
    defaultValues: {
      name: channel?.name ?? "",
      type: channel?.type ?? "WHATSAPP",
      provider: channel?.provider ?? "EVOLUTION",
      externalId: channel?.externalId ?? "",
      config: channel?.config ?? "",
      secretsRef: channel?.secretsRef ?? "",
      wabaId: readWabaId(channel?.config),
      ignoreGroups: channel?.ignoreGroups ?? true,
      status: channel?.status ?? "ACTIVE",
    },
  });

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{channel ? "Editar canal" : "Novo canal"}</DialogTitle>
        </DialogHeader>
        <Form {...form}>
          <form
            onSubmit={form.handleSubmit(({ wabaId, ...values }) =>
              onSubmit({
                ...values,
                config:
                  values.provider === "META_CLOUD"
                    ? writeWabaId(values.config, wabaId)
                    : values.config,
                type: values.provider === "META_INSTAGRAM" ? "INSTAGRAM" : "WHATSAPP",
              }),
            )}
            className="space-y-4"
          >
            <FormField
              control={form.control}
              name="name"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Nome</FormLabel>
                  <FormControl>
                    <Input placeholder="Ex.: Vendas WhatsApp" {...field} />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />
            <FormField
              control={form.control}
              name="provider"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Provedor</FormLabel>
                  <Select
                    value={field.value}
                    onValueChange={(v) => field.onChange(v as ChannelProvider)}
                  >
                    <FormControl>
                      <SelectTrigger>
                        <SelectValue placeholder="Provedor" />
                      </SelectTrigger>
                    </FormControl>
                    <SelectContent>
                      {(Object.keys(CHANNEL_PROVIDER_LABELS) as ChannelProvider[]).map((p) => (
                        <SelectItem key={p} value={p}>
                          {CHANNEL_PROVIDER_LABELS[p]}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <FormMessage />
                </FormItem>
              )}
            />
            <FormField
              control={form.control}
              name="externalId"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>
                    {form.watch("provider") === "META_CLOUD"
                      ? "Phone number ID (Meta)"
                      : form.watch("provider") === "META_INSTAGRAM"
                        ? "ID da conta profissional do Instagram"
                        : "Instância Evolution"}
                  </FormLabel>
                  <FormControl>
                    <Input
                      placeholder={
                        form.watch("provider") === "META_CLOUD"
                          ? "ID do número no WhatsApp Manager (ex.: 1234567890)"
                          : form.watch("provider") === "META_INSTAGRAM"
                            ? "ID ao lado da conta no painel da Meta (ex.: 17841400000000000)"
                            : "Nome da instância (ex.: comercial)"
                      }
                      {...field}
                    />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />
            {form.watch("provider") === "META_CLOUD" && (
              <FormField
                control={form.control}
                name="wabaId"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>{t("channel.waba")}</FormLabel>
                    <FormControl>
                      <Input inputMode="numeric" placeholder="Ex.: 102290129340398" {...field} />
                    </FormControl>
                    <p className="text-xs text-muted-foreground">{t("channel.wabaHint")}</p>
                    <FormMessage />
                  </FormItem>
                )}
              />
            )}
            <FormField
              control={form.control}
              name="config"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Configuração (JSON)</FormLabel>
                  <FormControl>
                    <Textarea placeholder="{}" {...field} />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />
            <FormField
              control={form.control}
              name="secretsRef"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Referência de secret</FormLabel>
                  <FormControl>
                    <Input
                      placeholder="Opcional: variável com a credencial (padrão EVOLUTION_API_KEY / META_WHATSAPP_ACCESS_TOKEN)"
                      {...field}
                    />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />
            {form.watch("provider") === "EVOLUTION" && (
              <FormField
                control={form.control}
                name="ignoreGroups"
                render={({ field }) => (
                  <FormItem className="flex items-center justify-between gap-4">
                    <div>
                      <FormLabel>Ignorar grupos</FormLabel>
                      <p className="text-xs text-muted-foreground">
                        Desligado, as mensagens de grupo aparecem no Inbox. A IA, os fluxos e os
                        follow-ups nunca respondem em grupo.
                      </p>
                    </div>
                    <FormControl>
                      <Switch checked={field.value} onCheckedChange={field.onChange} />
                    </FormControl>
                  </FormItem>
                )}
              />
            )}
            {channel && (
              <FormField
                control={form.control}
                name="status"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Status</FormLabel>
                    <Select
                      value={field.value}
                      onValueChange={(v) => field.onChange(v as ChannelStatus)}
                    >
                      <FormControl>
                        <SelectTrigger>
                          <SelectValue placeholder="Status" />
                        </SelectTrigger>
                      </FormControl>
                      <SelectContent>
                        {(Object.keys(CHANNEL_STATUS_LABELS) as ChannelStatus[]).map((s) => (
                          <SelectItem key={s} value={s}>
                            {CHANNEL_STATUS_LABELS[s]}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    <FormMessage />
                  </FormItem>
                )}
              />
            )}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                Cancelar
              </Button>
              <Button type="submit" disabled={isLoading}>
                {isLoading ? "Salvando…" : "Salvar"}
              </Button>
            </div>
          </form>
        </Form>
      </DialogContent>
    </Dialog>
  );
}
