"use client";

import { useState } from "react";
import { Check, Copy } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

/** Valor somente leitura com botão de copiar. */
export function CopyField({
  value,
  label,
  multiline,
}: {
  value: string;
  label: string;
  multiline?: boolean;
}) {
  const [copied, setCopied] = useState(false);
  const copy = () => {
    void navigator.clipboard?.writeText(value);
    setCopied(true);
  };
  return (
    <div className="flex items-start gap-2">
      {multiline ? (
        <pre
          aria-label={label}
          className="flex-1 overflow-x-auto rounded-md bg-muted p-2 font-mono text-xs"
        >
          {value}
        </pre>
      ) : (
        <Input
          aria-label={label}
          readOnly
          value={value}
          className="font-mono text-xs"
          onFocus={(e) => e.target.select()}
        />
      )}
      <Button
        type="button"
        variant="outline"
        size="icon"
        aria-label={`Copiar ${label}`}
        onClick={copy}
      >
        {copied ? <Check className="h-4 w-4" /> : <Copy className="h-4 w-4" />}
      </Button>
    </div>
  );
}
