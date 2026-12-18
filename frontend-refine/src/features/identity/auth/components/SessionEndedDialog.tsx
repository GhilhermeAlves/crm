"use client";

import { useEffect, useState } from "react";
import { LogIn } from "lucide-react";
import {
  AlertDialog,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Button } from "@/components/ui/button";
import { logoutWithGateway } from "@/lib/gateway-auth";
import { onSessionEnded } from "@/lib/session-events";
import { SESSION_PRIVACY_OVERLAY, loginPathForCurrentPage } from "../lib/session-idle";

/**
 * Aviso de novo login quando a sessão acaba no servidor — em geral pelo limite
 * de 4h desde o login. Esconde a tela atrás (LGPD) e leva ao login, voltando
 * depois para a mesma página. O logout antes do login garante que a senha seja
 * pedida de novo.
 */
export function SessionEndedDialog() {
  const [open, setOpen] = useState(false);
  const [leaving, setLeaving] = useState(false);

  useEffect(() => onSessionEnded(() => setOpen(true)), []);

  const handleLogin = () => {
    setLeaving(true);
    logoutWithGateway(loginPathForCurrentPage());
  };

  return (
    <AlertDialog open={open}>
      <AlertDialogContent
        overlayClassName={SESSION_PRIVACY_OVERLAY}
        onEscapeKeyDown={(event) => event.preventDefault()}
      >
        <AlertDialogHeader>
          <AlertDialogTitle>Sua sessão expirou</AlertDialogTitle>
          <AlertDialogDescription>
            Por segurança, cada acesso ao CRM dura no máximo 4 horas. Faça um novo login para
            continuar de onde parou.
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <Button onClick={handleLogin} disabled={leaving} autoFocus>
            <LogIn className="mr-2 h-4 w-4" aria-hidden="true" />
            Fazer login novamente
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
