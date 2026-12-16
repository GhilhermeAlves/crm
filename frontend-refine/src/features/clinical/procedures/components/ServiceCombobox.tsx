"use client";

import { useMemo, useState } from "react";
import { Check, ChevronsUpDown, Plus } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Command,
  CommandEmpty,
  CommandGroup,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { cn } from "@/lib/utils";

type Service = { id: string; name: string; price: number | null };

type Props = {
  id: string;
  services: Service[];
  value: string;
  /** Nome a mostrar quando o item escolhido não está mais na lista (ex.: desativado). */
  fallbackName?: string;
  disabled?: boolean;
  onChange: (id: string) => void;
  onCreate?: () => void;
};

/** Busca sem diferenciar maiúsculas nem acentos. */
const normalize = (text: string) =>
  text
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase();

const label = (service: Service) =>
  service.price
    ? `${service.name} — ${service.price.toLocaleString("pt-BR", { style: "currency", currency: "BRL" })}`
    : service.name;

/** Escolha de um procedimento do catálogo, com busca pelo nome. */
export function ServiceCombobox({
  id,
  services,
  value,
  fallbackName,
  disabled,
  onChange,
  onCreate,
}: Props) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState("");
  const filtered = useMemo(() => {
    const query = normalize(search.trim());
    return query ? services.filter((s) => normalize(s.name).includes(query)) : services;
  }, [services, search]);
  const selected = services.find((s) => s.id === value);
  const text = selected ? label(selected) : value ? fallbackName : undefined;

  const changeOpen = (next: boolean) => {
    setOpen(next);
    if (!next) setSearch("");
  };

  return (
    // modal: sem isso a lista não rola dentro do painel lateral.
    <Popover modal open={open} onOpenChange={changeOpen}>
      <PopoverTrigger asChild>
        <Button
          id={id}
          type="button"
          variant="outline"
          role="combobox"
          aria-expanded={open}
          disabled={disabled}
          className="w-full justify-between font-normal"
        >
          <span className={cn("truncate", !text && "text-muted-foreground")}>
            {text ?? "Selecione um procedimento"}
          </span>
          <ChevronsUpDown className="ml-2 h-4 w-4 shrink-0 opacity-50" />
        </Button>
      </PopoverTrigger>
      <PopoverContent className="w-[--radix-popover-trigger-width] p-0" align="start">
        <Command shouldFilter={false}>
          <CommandInput
            placeholder="Buscar procedimento pelo nome…"
            value={search}
            onValueChange={setSearch}
          />
          <CommandList>
            <CommandEmpty>
              {services.length === 0
                ? "Nenhum procedimento cadastrado."
                : "Nenhum procedimento encontrado."}
            </CommandEmpty>
            <CommandGroup>
              {filtered.map((service) => (
                <CommandItem
                  key={service.id}
                  value={service.id}
                  onSelect={() => {
                    onChange(service.id);
                    changeOpen(false);
                  }}
                >
                  <Check
                    className={cn(
                      "mr-2 h-4 w-4 shrink-0",
                      service.id === value ? "opacity-100" : "opacity-0",
                    )}
                  />
                  <span className="text-sm">{label(service)}</span>
                </CommandItem>
              ))}
            </CommandGroup>
          </CommandList>
        </Command>
        {onCreate && (
          <div className="border-t p-1">
            <Button
              type="button"
              variant="ghost"
              size="sm"
              className="w-full justify-start text-primary"
              onClick={() => {
                changeOpen(false);
                onCreate();
              }}
            >
              <Plus className="mr-2 h-3.5 w-3.5" /> Criar procedimento
            </Button>
          </div>
        )}
      </PopoverContent>
    </Popover>
  );
}
