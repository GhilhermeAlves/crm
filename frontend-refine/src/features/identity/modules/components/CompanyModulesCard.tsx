"use client";

import { useEffect, useState } from "react";
import { Loader2 } from "lucide-react";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useCompanyModules, useUpdateCompanyModules } from "../hooks/useCompanyModules";
import {
  SEGMENT_OPTIONS,
  type CompanyModuleName,
  type CompanySegment,
  moduleGroupsFor,
  modulesForSegment,
  withBundled,
} from "../types/modules.types";

/**
 * Especialidade e módulos da empresa — exclusivo do SUPER_ADMIN (dono da plataforma). A especialidade
 * é escolhida no cadastro e nunca muda (outra especialidade = outra empresa); só a empresa da
 * plataforma (segmentLocked = false) ainda pode trocar.
 */
export function CompanyModulesCard({ companyId }: { companyId: string }) {
  const { data, isLoading, isError } = useCompanyModules(companyId);
  const update = useUpdateCompanyModules(companyId);
  const { roles } = useAuth();
  const isPlatformAdmin = roles.includes("SUPER_ADMIN");
  const segmentLocked = data?.segmentLocked ?? true;
  const [segment, setSegment] = useState<CompanySegment>("GENERIC");
  const [modules, setModules] = useState<CompanyModuleName[]>([]);
  const [confirming, setConfirming] = useState(false);

  useEffect(() => {
    if (data) {
      setSegment(data.segment);
      setModules(data.enabledModules);
    }
  }, [data]);

  /** Liga ou desliga os módulos, junto com os que vêm dentro deles (MODULE_BUNDLES). */
  const setEnabled = (targets: CompanyModuleName[], checked: boolean) => {
    if (!isPlatformAdmin) return;
    const all = targets.flatMap(withBundled);
    setModules((current) =>
      checked
        ? [...current.filter((m) => !all.includes(m)), ...all]
        : current.filter((m) => !all.includes(m)),
    );
  };
  const toggle = (module: CompanyModuleName, checked: boolean) => setEnabled([module], checked);
  /** Liga ou desliga todos os módulos do grupo de uma vez. */
  const toggleGroup = (groupModules: CompanyModuleName[], checked: boolean) =>
    setEnabled(groupModules, checked);

  const handleSegmentChange = (value: CompanySegment) => {
    if (!isPlatformAdmin || segmentLocked) return;
    setSegment(value);
    setModules((current) => modulesForSegment(current, segment, value));
  };

  const segmentLabel = (value: CompanySegment | undefined) =>
    SEGMENT_OPTIONS.find((option) => option.value === value)?.label ?? value;
  const save = () => update.mutate({ segment, enabledModules: modules });

  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-base">Especialidade e módulos</CardTitle>
        <CardDescription>
          Define o que esta empresa enxerga no CRM. Pacientes funciona mesmo com o Comercial
          desligado.
        </CardDescription>
      </CardHeader>
      <CardContent className="space-y-5">
        {isLoading ? (
          <div className="flex items-center gap-2 text-sm text-muted-foreground">
            <Loader2 className="h-4 w-4 animate-spin" /> Carregando módulos…
          </div>
        ) : isError ? (
          <p className="text-sm text-destructive">Não foi possível carregar os módulos.</p>
        ) : (
          <>
            {segmentLocked ? (
              <div className="space-y-1">
                <p className="text-sm font-medium">Especialidade</p>
                <p className="text-base font-semibold" data-testid="company-segment">
                  {segmentLabel(segment)}
                </p>
                <p className="text-xs text-muted-foreground">
                  Escolhida no cadastro e não muda. Para atender outra especialidade, cadastre outra
                  empresa.
                </p>
              </div>
            ) : (
              <div className="space-y-2">
                <Label htmlFor="company-segment">Especialidade</Label>
                <Select
                  value={segment}
                  onValueChange={(v) => handleSegmentChange(v as CompanySegment)}
                  disabled={!isPlatformAdmin}
                >
                  <SelectTrigger id="company-segment" className="max-w-sm">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {SEGMENT_OPTIONS.map((option) => (
                      <SelectItem key={option.value} value={option.value}>
                        {option.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            )}

            <fieldset>
              <legend className="mb-4 text-sm font-medium">Módulos habilitados</legend>
              {/* Duas colunas para a lista não ficar comprida; o grupo não quebra entre elas. */}
              <div className="gap-x-10 md:columns-2">
                {moduleGroupsFor(segment).map((group) => {
                  const groupModules = group.options.map((option) => option.value);
                  const on = groupModules.filter((m) => modules.includes(m)).length;
                  const groupId = `module-group-${group.title}`;
                  return (
                    <div key={group.title} className="mb-6 break-inside-avoid space-y-3">
                      <div className="flex items-center gap-2 border-b pb-2">
                        <Checkbox
                          id={groupId}
                          aria-label={`Todos os módulos de ${group.title}`}
                          checked={
                            on === groupModules.length ? true : on === 0 ? false : "indeterminate"
                          }
                          disabled={!isPlatformAdmin}
                          onCheckedChange={(checkedState) =>
                            toggleGroup(groupModules, checkedState === true)
                          }
                        />
                        <Label
                          htmlFor={groupId}
                          className="text-base font-semibold text-foreground"
                        >
                          {group.title}
                        </Label>
                      </div>
                      {group.options.map((option) => {
                        const checked = modules.includes(option.value);
                        return (
                          <div key={option.value} className="flex items-start gap-3 pl-1">
                            <Checkbox
                              id={`module-${option.value}`}
                              checked={checked}
                              disabled={!isPlatformAdmin}
                              onCheckedChange={(checkedState) =>
                                toggle(option.value, checkedState === true)
                              }
                            />
                            <div className="grid gap-0.5">
                              <Label htmlFor={`module-${option.value}`}>{option.label}</Label>
                              <p className="text-xs text-muted-foreground">{option.description}</p>
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  );
                })}
              </div>
            </fieldset>

            {isPlatformAdmin && (
              <Button
                type="button"
                disabled={update.isPending}
                onClick={() => (segment !== data?.segment ? setConfirming(true) : save())}
              >
                {update.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
                Salvar módulos
              </Button>
            )}
            {!isPlatformAdmin && (
              <p className="text-xs text-muted-foreground">
                Somente o dono do CRM pode alterar os módulos.
              </p>
            )}
          </>
        )}
      </CardContent>

      <AlertDialog open={confirming} onOpenChange={setConfirming}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Mudar para {segmentLabel(segment)}?</AlertDialogTitle>
            <AlertDialogDescription>
              Todos os usuários desta empresa passam a ver só os dados de {segmentLabel(segment)}:
              pacientes, conversas, agenda, funil, financeiro e demais telas. Os dados de{" "}
              {segmentLabel(data?.segment)} não são apagados e voltam a aparecer quando a empresa
              retornar a essa especialidade. Mensagens, campanhas e retornos agendados nela ficam
              parados até lá.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancelar</AlertDialogCancel>
            <AlertDialogAction onClick={save}>Mudar especialidade</AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </Card>
  );
}
