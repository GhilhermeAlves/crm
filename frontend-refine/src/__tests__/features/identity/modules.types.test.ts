import { describe, expect, it } from "vitest";
import { moduleGroupsFor } from "@/features/identity/modules/types/modules.types";

const options = (segment: string) => moduleGroupsFor(segment).flatMap((group) => group.options);
const group = (segment: string, title: string) =>
  moduleGroupsFor(segment)
    .find((g) => g.title === title)!
    .options.map((o) => o.label);

describe("moduleGroupsFor", () => {
  it("nas clínicas Pacientes fica no grupo Pessoas, separado de Pessoas", () => {
    expect(group("DENTAL", "Pessoas").slice(0, 2)).toEqual(["Pacientes", "Pessoas"]);
    expect(group("DENTAL", "Principal")).not.toContain("Pacientes");
  });

  it("fora da saúde não há Pacientes e o módulo inclui Clientes", () => {
    expect(group("GENERIC", "Pessoas")[0]).toBe("Pessoas e Clientes");
  });

  it("Tricologia é especialidade, não módulo", () => {
    for (const segment of ["GENERIC", "DENTAL", "TRICHOLOGY"]) {
      expect(options(segment).map((o) => o.value)).not.toContain("TRICHOLOGY");
    }
  });
});
