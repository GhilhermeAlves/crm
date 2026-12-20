"use client";

import { Suspense, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { Card, CardContent } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { CardFeesPanel } from "@/features/finance/credit/components/CardFeesPanel";
import { CreditSimulator } from "@/features/finance/credit/components/CreditSimulator";
import { parseBRLToCents } from "@/features/finance/utils/money";
import { ROUTES } from "@/lib/constants";

/** Simulador de crédito e taxas do cartão na mesma tela: o simulador usa as taxas. */
export default function CreditSimulatorPage() {
  return (
    <Suspense>
      <SimulatorTabs />
    </Suspense>
  );
}

function SimulatorTabs() {
  const router = useRouter();
  const tab = useSearchParams().get("aba") === "taxas" ? "taxas" : "simulador";

  return (
    <div className="w-full space-y-6 p-4 sm:p-6">
      <div>
        <h1 className="text-2xl font-semibold">Simulador e taxas</h1>
        <p className="text-sm text-muted-foreground">
          Veja quanto fica cada parcelamento no cartão e cadastre as taxas da maquininha.
        </p>
      </div>
      <Tabs
        value={tab}
        onValueChange={(value) =>
          router.replace(
            value === "taxas" ? ROUTES.FINANCE_CARD_FEES : ROUTES.FINANCE_CREDIT_SIMULATOR,
          )
        }
      >
        <TabsList>
          <TabsTrigger value="simulador">Simulador de crédito</TabsTrigger>
          <TabsTrigger value="taxas">Taxas do cartão</TabsTrigger>
        </TabsList>
        <TabsContent value="simulador" className="mt-4">
          <SimulatorPanel />
        </TabsContent>
        <TabsContent value="taxas" className="mt-4">
          <CardFeesPanel />
        </TabsContent>
      </Tabs>
    </div>
  );
}

function SimulatorPanel() {
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const [amount, setAmount] = useState("");
  const cents = parseBRLToCents(amount);
  const valid = cents != null && cents > 0;

  return (
    <Card>
      <CardContent className="space-y-6 pt-6">
        <div className="max-w-xs space-y-1">
          <Label htmlFor="credit-amount">Valor da venda (R$)</Label>
          <Input
            id="credit-amount"
            inputMode="decimal"
            placeholder="0,00"
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
          />
        </div>
        {valid ? (
          <CreditSimulator amountCents={cents} companyId={companyId} />
        ) : (
          <p className="text-sm text-muted-foreground">Informe um valor para simular.</p>
        )}
      </CardContent>
    </Card>
  );
}
