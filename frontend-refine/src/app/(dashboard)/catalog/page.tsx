"use client";

import { Suspense } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { PageTitle } from "@/components/common/PageTitle";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { ROUTES } from "@/lib/constants";
import { ServicesPanel } from "@/features/masterdata/catalog/components/ServicesPanel";
import { ProductsPanel } from "@/features/sales/products/components/ProductsPanel";

const TABS = ["produtos", "servicos"] as const;
type CatalogTab = (typeof TABS)[number];

/**
 * Catálogo: produtos e serviços são os mesmos itens (`/catalog` na API), cada tipo numa aba.
 * Antes eram duas telas, Produtos (Comercial) e Catálogo (Gestão).
 */
export default function CatalogPage() {
  return (
    <Suspense>
      <CatalogTabs />
    </Suspense>
  );
}

function CatalogTabs() {
  const router = useRouter();
  const requested = useSearchParams().get("tab");
  const tab: CatalogTab = TABS.includes(requested as CatalogTab)
    ? (requested as CatalogTab)
    : "produtos";

  return (
    <div className="w-full space-y-4">
      <div className="space-y-1">
        <PageTitle>Catálogo</PageTitle>
        <p className="text-sm text-muted-foreground">
          O que a empresa vende e os serviços que oferece. Os itens ativos podem ser consultados
          pelo agente de IA.
        </p>
      </div>
      <Tabs value={tab} onValueChange={(value) => router.replace(`${ROUTES.CATALOG}?tab=${value}`)}>
        <TabsList>
          <TabsTrigger value="produtos">Produtos</TabsTrigger>
          <TabsTrigger value="servicos">Serviços</TabsTrigger>
        </TabsList>
        <TabsContent value="produtos" className="pt-2">
          <ProductsPanel />
        </TabsContent>
        <TabsContent value="servicos" className="pt-2">
          <ServicesPanel />
        </TabsContent>
      </Tabs>
    </div>
  );
}
