import { describe, expect, it } from "vitest";
import {
  moduleGroupsFor,
  modulesForSegment,
} from "@/features/identity/modules/types/modules.types";

const options = (segment: string) => moduleGroupsFor(segment).flatMap((group) => group.options);
const group = (segment: string, title: string) =>
  moduleGroupsFor(segment)
    .find((g) => g.title === title)!
    .options.map((o) => o.label);

describe("moduleGroupsFor", () => {
  it("nas clínicas Pacientes e Pessoas ficam no grupo Principal, separados", () => {
    expect(group("DENTAL", "Principal")).toEqual(expect.arrayContaining(["Pacientes", "Pessoas"]));
    expect(moduleGroupsFor("DENTAL").map((g) => g.title)).not.toContain("Pessoas");
  });

  it("fora da saúde não há Pacientes e o módulo inclui Clientes", () => {
    expect(group("GENERIC", "Principal")).not.toContain("Pacientes");
    expect(group("GENERIC", "Principal")).toContain("Pessoas e Clientes");
  });

  it("Tricologia é especialidade, não módulo", () => {
    for (const segment of ["GENERIC", "DENTAL", "TRICHOLOGY"]) {
      expect(options(segment).map((o) => o.value)).not.toContain("TRICHOLOGY");
    }
  });
});

describe("modulesForSegment", () => {
  it("mantém os módulos da empresa ao trocar de especialidade", () => {
    expect(modulesForSegment(["CRM", "INVENTORY", "PATIENTS"], "TRICHOLOGY", "DENTAL")).toEqual([
      "CRM",
      "INVENTORY",
      "PATIENTS",
    ]);
  });

  it("respeita Pacientes desligado entre especialidades de saúde", () => {
    expect(modulesForSegment(["CRM"], "DENTAL", "TRICHOLOGY")).toEqual(["CRM"]);
  });

  it("liga Pacientes ao entrar em uma especialidade de saúde", () => {
    expect(modulesForSegment(["CRM"], "GENERIC", "DENTAL")).toEqual(["CRM", "PATIENTS"]);
  });
});
