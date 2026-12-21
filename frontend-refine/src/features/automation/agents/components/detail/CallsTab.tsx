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

/**
 * Aba Ligações. O sistema ainda não recebe chamadas de voz do WhatsApp: o atendimento de ligações fica
 * desligado e marcado "em breve", para a tela não prometer o que não existe. A voz das mensagens de
 * áudio já funciona (responder com áudio).
 */
export function CallsTab({ draft, onSettings }: DraftProps) {
  const s = draft.settings;
  return (
    <div className="space-y-4">
      <Section title="Mensagens de áudio">
        <FieldRow
          label="Voz das mensagens de áudio"
          help="Usada quando o agente responde com áudio (aba Persona › Comportamento)."
        >
          <Choice
            label="Voz das mensagens de áudio"
            value={s.voiceName}
            options={asOptions(VOICES)}
            onChange={(v) => onSettings({ voiceName: v })}
          />
        </FieldRow>
      </Section>
      <Section
        title="Ligações (em breve)"
        description="O agente ainda não atende chamadas de voz. Quem ligar para o número não será atendido pela IA."
      >
        <FieldRow label="Atender ligações" help="Disponível em breve.">
          <Switch aria-label="Atender ligações" checked={false} disabled />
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
    </div>
  );
}
