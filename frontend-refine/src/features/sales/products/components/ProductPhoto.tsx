"use client";

import { ShoppingBag } from "lucide-react";
import { cn } from "@/lib/utils";
import { useProductPhoto } from "../hooks/useProducts";

/** Foto do produto ou a sacola quando não tem. */
export function ProductPhoto({
  companyId,
  photoId,
  className,
}: {
  companyId: string | null;
  photoId: string | null;
  className?: string;
}) {
  const { data: url } = useProductPhoto(companyId, photoId);
  return (
    <span
      className={cn(
        "flex shrink-0 items-center justify-center overflow-hidden rounded-md border bg-muted/40",
        className ?? "h-9 w-9",
      )}
    >
      {url ? (
        // eslint-disable-next-line @next/next/no-img-element
        <img src={url} alt="" className="h-full w-full object-cover" />
      ) : (
        <ShoppingBag className="h-4 w-4 text-muted-foreground" aria-hidden />
      )}
    </span>
  );
}
