import { useState } from "react";
import { Filter } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Label } from "@/components/ui/label";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { DateInput } from "@/components/ui/date-input";
import type { InboxAgent, InboxExtraFilters } from "../../types/omnichannel.types";

type Props = {
  value: InboxExtraFilters;
  onChange: (value: InboxExtraFilters) => void;
  agents: InboxAgent[];
  /** Etiquetas de clientes em uso. */
  tags?: { id: string; name: string }[];
  onOpenChange?: (open: boolean) => void;
};

const SELECT_CLASS = "h-9 w-full rounded-md border border-input bg-background px-2 text-sm";

/** Filtros aplicados ao mesmo tempo; os contadores das abas também os respeitam. */
export function InboxFilters({ value, onChange, agents, tags = [], onOpenChange }: Props) {
  const [open, setOpen] = useState(false);
  const active = Object.keys(value).length;
  // Filtro vazio sai do objeto, para não contar como ativo.
  const set = (patch: InboxExtraFilters) =>
    onChange(
      Object.fromEntries(
        Object.entries({ ...value, ...patch }).filter(([, v]) => v !== undefined && v !== ""),
      ) as InboxExtraFilters,
    );

  return (
    <Popover
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        onOpenChange?.(next);
      }}
    >
      <PopoverTrigger asChild>
        <Button
          type="button"
          variant="outline"
          size="icon"
          className={cn("relative h-9 w-9 shrink-0", active > 0 && "border-primary text-primary")}
          aria-label={active > 0 ? t("filter.openActive", { n: active }) : t("filter.open")}
          title={t("filter.open")}
        >
          <Filter className="h-4 w-4" />
          {active > 0 && (
            <span className="absolute -right-1 -top-1 rounded-full bg-primary px-1 text-[10px] font-semibold leading-4 text-primary-foreground">
              {active}
            </span>
          )}
        </Button>
      </PopoverTrigger>
      <PopoverContent align="end" className="w-72 space-y-3">
        {agents.length > 0 && (
          <div className="space-y-1">
            <Label htmlFor="filter-assignee">{t("filter.assignee")}</Label>
            <select
              id="filter-assignee"
              className={SELECT_CLASS}
              value={value.assigneeId ?? ""}
              onChange={(e) => set({ assigneeId: e.target.value })}
            >
              <option value="">{t("filter.any")}</option>
              {agents.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.name}
                </option>
              ))}
            </select>
          </div>
        )}
        {tags.length > 0 && (
          <div className="space-y-1">
            <Label htmlFor="filter-tag">{t("filter.tag")}</Label>
            <select
              id="filter-tag"
              className={SELECT_CLASS}
              value={value.tagId ?? ""}
              onChange={(e) => set({ tagId: e.target.value })}
            >
              <option value="">{t("filter.any")}</option>
              {tags.map((tag) => (
                <option key={tag.id} value={tag.id}>
                  {tag.name}
                </option>
              ))}
            </select>
          </div>
        )}
        <div className="space-y-1">
          <Label htmlFor="filter-type">{t("filter.type")}</Label>
          <select
            id="filter-type"
            className={SELECT_CLASS}
            value={value.group === undefined ? "" : String(value.group)}
            onChange={(e) =>
              set({ group: e.target.value === "" ? undefined : e.target.value === "true" })
            }
          >
            <option value="">{t("filter.any")}</option>
            <option value="false">{t("filter.type.individual")}</option>
            <option value="true">{t("filter.type.group")}</option>
          </select>
        </div>
        <div className="space-y-1">
          <Label htmlFor="filter-window">{t("filter.window")}</Label>
          <select
            id="filter-window"
            className={SELECT_CLASS}
            value={value.window ?? ""}
            onChange={(e) =>
              set({ window: (e.target.value || undefined) as InboxExtraFilters["window"] })
            }
          >
            <option value="">{t("filter.any")}</option>
            <option value="OPEN">{t("filter.window.open")}</option>
            <option value="CLOSING">{t("filter.window.closing")}</option>
            <option value="CLOSED">{t("filter.window.closed")}</option>
          </select>
        </div>
        <fieldset className="space-y-1">
          <legend className="text-sm font-medium">{t("filter.lastMessage")}</legend>
          <div className="flex items-center gap-2">
            <DateInput
              type="date"
              className="h-9"
              aria-label={t("filter.from")}
              value={value.lastFrom ?? ""}
              max={value.lastTo}
              onChange={(e) => set({ lastFrom: e.target.value })}
            />
            <DateInput
              type="date"
              className="h-9"
              aria-label={t("filter.to")}
              value={value.lastTo ?? ""}
              min={value.lastFrom}
              onChange={(e) => set({ lastTo: e.target.value })}
            />
          </div>
        </fieldset>
        <div className="flex items-center gap-2">
          <Checkbox
            id="filter-unread"
            checked={!!value.unreadOnly}
            onCheckedChange={(checked) => set({ unreadOnly: checked === true || undefined })}
          />
          <Label htmlFor="filter-unread">{t("filter.unread")}</Label>
        </div>
        <Button
          type="button"
          variant="ghost"
          size="sm"
          className="w-full"
          disabled={active === 0}
          onClick={() => onChange({})}
        >
          {t("filter.clear")}
        </Button>
      </PopoverContent>
    </Popover>
  );
}
