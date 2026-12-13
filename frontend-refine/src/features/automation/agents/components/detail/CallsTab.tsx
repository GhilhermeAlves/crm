"use client";

import { Switch } from "@/components/ui/switch";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import type { DraftProps } from "./draft";
import { FieldRow, Section } from "./Section";

const VOICES = ["coral", "alloy", "ash", "ballad", "echo", "sage", "shimmer", "verse"];
const CALL_VOICES = ["marin", "cedar", ...VOICES];
const PACES = [
  { value: "devagar", label: "Devagar" },
  { value: "normal", label: "Normal" },
  { value: "rapido", label: "Rápido" },
];

function Choice({
  value,
  options,
  onChange,
  label,
}: {
  value: string;
  options: { value: string; label: string }[];
  onChange: (v: string) => void;
  label: string;
}) {
  return (
    <Select value={value} onValueChange={onChange}>
      <SelectTrigger className="w-40" aria-label={label}>
        <SelectValue />
      </SelectTrigger>
      <SelectContent>
        {options.map((o) => (
          <SelectItem key={o.value} value={o.value}>
            {o.label}
          </SelectItem>
        ))}
      </SelectContent>
    </Select>
  );
}

const asOptions = (list: string[]) => list.map((v) => ({ value: v, label: v }));

/** Aba Ligações: atender chamadas e voz usada em áudio e telefone. */
export function CallsTab({ draft, onSettings }: DraftProps) {
  const s = draft.settings;
  return (
    <div className="space-y-4">
      <Section title="Ligações">
        <FieldRow label="Atender ligações" help="O agente atende chamadas de voz do canal.">
          <Switch
            aria-label="Atender ligações"
            checked={s.answerCalls}
            onCheckedChange={(v) => onSettings({ answerCalls: v })}
          />
        </FieldRow>
        <FieldRow label="Voz das mensagens de áudio">
          <Choice
            label="Voz das mensagens de áudio"
            value={s.voiceName}
            options={asOptions(VOICES)}
            onChange={(v) => onSettings({ voiceName: v })}
          />
        </FieldRow>
        <FieldRow label="Voz na ligação">
          <Choice
            label="Voz na ligação"
            value={s.callVoice}
            options={asOptions(CALL_VOICES)}
            onChange={(v) => onSettings({ callVoice: v })}
          />
        </FieldRow>
        <FieldRow label="Ritmo da fala">
          <Choice
            label="Ritmo da fala"
            value={s.callPace}
            options={PACES}
            onChange={(v) => onSettings({ callPace: v })}
          />
        </FieldRow>
      </Section>
      <Section title="Como as ligações funcionam">
        <ul className="list-disc space-y-1 pl-5 text-sm text-muted-foreground">
          <li>Boleto, Pix e links são enviados pelo WhatsApp durante ou depois da ligação.</li>
          <li>Fora do horário de atendimento, cria a tarefa &quot;Retornar ligação&quot;.</li>
          <li>Ao desligar, grava um resumo da chamada na conversa do cliente.</li>
        </ul>
      </Section>
    </div>
  );
}
