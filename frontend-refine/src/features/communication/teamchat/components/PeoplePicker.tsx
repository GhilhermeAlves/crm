import { useState } from "react";
import { t } from "@/i18n";
import { Input } from "@/components/ui/input";
import { PresenceDot } from "@/features/communication/omnichannel/components/PresenceDot";
import type { TeamPerson } from "../types/teamChat.types";

type Props = {
  people: TeamPerson[];
  selected: string[];
  onChange: (ids: string[]) => void;
};

/** Escolha de pessoas da equipe, com busca por nome. */
export function PeoplePicker({ people, selected, onChange }: Props) {
  const [query, setQuery] = useState("");
  const q = query.trim().toLowerCase();
  const shown = people.filter((p) => p.name.toLowerCase().includes(q));
  return (
    <div className="space-y-2">
      <Input
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder={t("team.searchPeople")}
        aria-label={t("team.searchPeople")}
      />
      <ul className="max-h-60 overflow-y-auto rounded-md border">
        {shown.length === 0 && (
          <li className="p-3 text-sm text-muted-foreground">{t("team.noPeople")}</li>
        )}
        {shown.map((person) => (
          <li key={person.id}>
            <label className="flex cursor-pointer items-center gap-2 px-3 py-2 text-sm hover:bg-muted">
              <input
                type="checkbox"
                checked={selected.includes(person.id)}
                onChange={(e) =>
                  onChange(
                    e.target.checked
                      ? [...selected, person.id]
                      : selected.filter((id) => id !== person.id),
                  )
                }
              />
              <PresenceDot presence={person.presence} />
              <span className="truncate">{person.name}</span>
            </label>
          </li>
        ))}
      </ul>
    </div>
  );
}
