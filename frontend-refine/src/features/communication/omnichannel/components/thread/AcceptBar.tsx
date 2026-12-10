import { Loader2, UserCheck } from "lucide-react";
import { Button } from "@/components/ui/button";

type Props = {
  onAccept: () => void;
  pending?: boolean;
};

/** Ocupa o lugar do campo de digitação enquanto a conversa não tem dono. */
export function AcceptBar({ onAccept, pending = false }: Props) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/40 px-4 py-3">
      <div className="text-sm">
        <p className="font-medium">Conversa aguardando atendimento</p>
        <p className="text-xs text-muted-foreground">Aceite para assumir e começar a responder.</p>
      </div>
      <Button type="button" onClick={onAccept} disabled={pending}>
        {pending ? <Loader2 className="h-4 w-4 animate-spin" /> : <UserCheck className="h-4 w-4" />}
        Aceitar
      </Button>
    </div>
  );
}
