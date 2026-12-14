import type { ChannelProvider } from "@/features/communication/omnichannel/types/omnichannel.types";
import { cn } from "@/lib/utils";

type LogoProps = { className?: string };

/** Marca do WhatsApp (balão verde com o fone). */
export function WhatsAppLogo({ className }: LogoProps) {
  return (
    <svg viewBox="0 0 32 32" className={cn("h-8 w-8", className)} aria-hidden="true">
      <path
        fill="#25D366"
        d="M16 2.5C8.56 2.5 2.5 8.5 2.5 15.9c0 2.37.63 4.68 1.82 6.71L2.4 29.5l7.08-1.86A13.5 13.5 0 0 0 16 29.3c7.44 0 13.5-6 13.5-13.4S23.44 2.5 16 2.5Z"
      />
      <path
        fill="#fff"
        d="M23.1 19.4c-.39-.2-2.3-1.13-2.66-1.26-.36-.13-.62-.2-.88.2-.26.39-1 1.26-1.23 1.52-.23.26-.45.29-.84.1-.39-.2-1.65-.6-3.14-1.93-1.16-1.03-1.94-2.3-2.17-2.69-.23-.39-.02-.6.17-.8.18-.17.39-.45.58-.68.2-.23.26-.39.39-.65.13-.26.07-.49-.03-.68-.1-.2-.88-2.1-1.2-2.88-.32-.76-.64-.65-.88-.67h-.75c-.26 0-.68.1-1.04.49-.36.39-1.36 1.33-1.36 3.24 0 1.91 1.4 3.76 1.59 4.02.2.26 2.75 4.18 6.66 5.86.93.4 1.66.64 2.22.82.93.3 1.78.25 2.45.15.75-.11 2.3-.94 2.62-1.84.33-.9.33-1.68.23-1.84-.1-.16-.36-.26-.75-.45Z"
      />
    </svg>
  );
}

/** Variante "Lite" (QR code): a mesma marca com contorno. */
export function WhatsAppLiteLogo({ className }: LogoProps) {
  return (
    <span className={cn("relative inline-flex", className)}>
      <WhatsAppLogo className="h-full w-full" />
      <span className="absolute -bottom-1 -right-1 rounded bg-background px-1 text-[9px] font-bold leading-tight text-[#128C7E] ring-1 ring-[#128C7E]">
        QR
      </span>
    </span>
  );
}

/** Marca do Instagram (gradiente com a câmera). */
export function InstagramLogo({ className }: LogoProps) {
  return (
    <svg viewBox="0 0 32 32" className={cn("h-8 w-8", className)} aria-hidden="true">
      <defs>
        <radialGradient id="ig-grad" cx="30%" cy="107%" r="150%">
          <stop offset="0" stopColor="#fdf497" />
          <stop offset="0.05" stopColor="#fdf497" />
          <stop offset="0.45" stopColor="#fd5949" />
          <stop offset="0.6" stopColor="#d6249f" />
          <stop offset="0.9" stopColor="#285AEB" />
        </radialGradient>
      </defs>
      <rect x="2" y="2" width="28" height="28" rx="8" fill="url(#ig-grad)" />
      <rect x="8" y="8" width="16" height="16" rx="5" fill="none" stroke="#fff" strokeWidth="2.2" />
      <circle cx="16" cy="16" r="3.8" fill="none" stroke="#fff" strokeWidth="2.2" />
      <circle cx="21.2" cy="10.8" r="1.2" fill="#fff" />
    </svg>
  );
}

/** Marca do Gmail (envelope com o "M" nas cores do Google). */
export function GmailLogo({ className }: LogoProps) {
  return (
    <svg viewBox="0 0 32 32" className={cn("h-8 w-8", className)} aria-hidden="true">
      <path fill="#4285F4" d="M4 26h5V14.5L2 9.5V24a2 2 0 0 0 2 2Z" />
      <path fill="#34A853" d="M23 26h5a2 2 0 0 0 2-2V9.5l-7 5Z" />
      <path fill="#FBBC04" d="M23 7.5v7l7-5V8c0-2.47-2.82-3.88-4.8-2.4Z" />
      <path fill="#EA4335" d="M9 14.5v-7l7 5.25 7-5.25v7l-7 5.25Z" />
      <path fill="#C5221F" d="M2 8v1.5l7 5v-7L6.8 5.6C4.82 4.12 2 5.53 2 8Z" />
    </svg>
  );
}

/** E-mail genérico (IMAP/SMTP). */
export function MailServerLogo({ className }: LogoProps) {
  return (
    <svg viewBox="0 0 32 32" className={cn("h-8 w-8", className)} aria-hidden="true">
      <rect x="3" y="7" width="26" height="18" rx="3" fill="#64748B" />
      <path d="m4.5 9 11.5 8.5L27.5 9" fill="none" stroke="#fff" strokeWidth="2" />
    </svg>
  );
}

export function ChannelProviderLogo({
  provider,
  className,
}: {
  provider: ChannelProvider;
  className?: string;
}) {
  switch (provider) {
    case "META_CLOUD":
      return <WhatsAppLogo className={className} />;
    case "EVOLUTION":
      return <WhatsAppLiteLogo className={cn("h-8 w-8", className)} />;
    case "META_INSTAGRAM":
      return <InstagramLogo className={className} />;
    case "EMAIL_GMAIL":
      return <GmailLogo className={className} />;
    case "EMAIL_IMAP":
      return <MailServerLogo className={className} />;
    default:
      return <MailServerLogo className={className} />;
  }
}
