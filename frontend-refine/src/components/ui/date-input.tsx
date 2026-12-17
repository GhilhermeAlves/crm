"use client";

import * as React from "react";
import { format, isValid, parseISO } from "date-fns";
import { CalendarIcon, ChevronLeft, ChevronRight } from "lucide-react";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
import { Input, type InputProps } from "@/components/ui/input";
import { Popover, PopoverAnchor, PopoverContent } from "@/components/ui/popover";

const MONTHS = ["Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez"];

type DateInputType = "date" | "datetime-local" | "month";

export interface DateInputProps extends Omit<InputProps, "type"> {
  type?: DateInputType;
}

const toDate = (value: unknown) => {
  if (typeof value !== "string" || !value) return undefined;
  const date = parseISO(value);
  return isValid(date) ? date : undefined;
};

/** Grava no input como se a pessoa tivesse digitado: vale para onChange e para o register do formulário. */
function typeInto(input: HTMLInputElement, value: string) {
  Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value")?.set?.call(input, value);
  input.dispatchEvent(new Event("input", { bubbles: true }));
}

/**
 * Campo de data padrão do sistema: aceita digitação e abre o calendário. Recebe as mesmas props
 * e devolve os mesmos valores do input nativo (yyyy-MM-dd, yyyy-MM-ddTHH:mm ou yyyy-MM).
 */
const DateInput = React.forwardRef<HTMLInputElement, DateInputProps>(
  (
    { type = "date", className, disabled, readOnly, min, max, onClick, onChange, ...props },
    ref,
  ) => {
    const inputRef = React.useRef<HTMLInputElement>(null);
    const wrapperRef = React.useRef<HTMLDivElement>(null);
    const [open, setOpen] = React.useState(false);
    const [current, setCurrent] = React.useState("");
    const [year, setYear] = React.useState(() => new Date().getFullYear());
    const locked = disabled || readOnly;

    React.useImperativeHandle(ref, () => inputRef.current as HTMLInputElement);

    const show = () => {
      if (locked) return;
      const value = inputRef.current?.value ?? "";
      setCurrent(value);
      setYear((toDate(value) ?? new Date()).getFullYear());
      setOpen(true);
    };

    const pick = (value: string, close = true) => {
      if (!inputRef.current) return;
      typeInto(inputRef.current, value);
      setCurrent(value);
      if (close) setOpen(false);
    };

    const selected = toDate(current);
    const time = current.includes("T") ? current.slice(11, 16) : "08:00";
    const pickDay = (day: Date) => {
      const date = format(day, "yyyy-MM-dd");
      if (type === "date") pick(date);
      else pick(`${date}T${time}`, false);
    };
    const minDate = toDate(min);
    const maxDate = toDate(max);

    return (
      <Popover open={open} onOpenChange={setOpen}>
        <PopoverAnchor asChild>
          <div ref={wrapperRef} className={cn("relative h-10 w-full text-sm", className)}>
            <Input
              {...props}
              ref={inputRef}
              type={type}
              min={min}
              max={max}
              disabled={disabled}
              readOnly={readOnly}
              className="h-full py-0 pr-9 [font-size:inherit] [&::-webkit-calendar-picker-indicator]:hidden"
              onChange={(event) => {
                setCurrent(event.target.value);
                onChange?.(event);
              }}
              onClick={(event) => {
                onClick?.(event);
                // No celular o próprio campo já abre o seletor do aparelho.
                if (!window.matchMedia?.("(pointer: coarse)").matches) show();
              }}
            />
            <button
              type="button"
              aria-label="Abrir calendário"
              disabled={locked}
              onClick={() => (open ? setOpen(false) : show())}
              className="absolute inset-y-0 right-0 flex w-9 items-center justify-center rounded-r-md text-muted-foreground hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:pointer-events-none disabled:opacity-50"
            >
              <CalendarIcon className="h-4 w-4" />
            </button>
          </div>
        </PopoverAnchor>
        <PopoverContent
          className="w-auto p-0"
          align="start"
          // O foco continua no campo, para quem prefere digitar.
          onOpenAutoFocus={(event) => event.preventDefault()}
          onInteractOutside={(event) => {
            if (wrapperRef.current?.contains(event.target as Node)) event.preventDefault();
          }}
        >
          {type === "month" ? (
            <div className="w-64 space-y-3 p-3">
              <div className="flex items-center justify-between">
                <Button
                  type="button"
                  variant="outline"
                  size="icon"
                  className="h-7 w-7"
                  aria-label="Ano anterior"
                  onClick={() => setYear(year - 1)}
                >
                  <ChevronLeft className="h-4 w-4" />
                </Button>
                <span className="text-sm font-medium">{year}</span>
                <Button
                  type="button"
                  variant="outline"
                  size="icon"
                  className="h-7 w-7"
                  aria-label="Próximo ano"
                  onClick={() => setYear(year + 1)}
                >
                  <ChevronRight className="h-4 w-4" />
                </Button>
              </div>
              <div className="grid grid-cols-3 gap-2">
                {MONTHS.map((label, index) => {
                  const value = `${year}-${String(index + 1).padStart(2, "0")}`;
                  return (
                    <Button
                      key={label}
                      type="button"
                      size="sm"
                      variant={value === current ? "default" : "ghost"}
                      disabled={(!!min && value < String(min)) || (!!max && value > String(max))}
                      onClick={() => pick(value)}
                    >
                      {label}
                    </Button>
                  );
                })}
              </div>
            </div>
          ) : (
            <Calendar
              key={current}
              mode="single"
              captionLayout="dropdown"
              selected={selected}
              onSelect={(day) => day && pickDay(day)}
              defaultMonth={selected ?? minDate}
              startMonth={new Date(1900, 0)}
              endMonth={new Date(2100, 11)}
              disabled={[
                ...(minDate ? [{ before: minDate }] : []),
                ...(maxDate ? [{ after: maxDate }] : []),
              ]}
            />
          )}
          <div className="flex items-center justify-between gap-2 border-t p-2">
            <Button type="button" variant="ghost" size="sm" onClick={() => pick("")}>
              Limpar
            </Button>
            {type === "datetime-local" && (
              <div className="flex items-center gap-2">
                <Input
                  type="time"
                  aria-label="Horário"
                  className="h-8 w-28"
                  value={time}
                  disabled={!selected}
                  onChange={(event) =>
                    selected &&
                    event.target.value &&
                    pick(`${format(selected, "yyyy-MM-dd")}T${event.target.value}`, false)
                  }
                />
                <Button type="button" size="sm" onClick={() => setOpen(false)}>
                  Pronto
                </Button>
              </div>
            )}
          </div>
        </PopoverContent>
      </Popover>
    );
  },
);
DateInput.displayName = "DateInput";

export { DateInput };
