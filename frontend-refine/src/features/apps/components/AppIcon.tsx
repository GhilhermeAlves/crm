import {
  BarChart3,
  Bot,
  Building2,
  CalendarDays,
  Code2,
  Filter,
  Headphones,
  Hotel,
  type LucideIcon,
  Package,
  Pill,
  Server,
  Sheet,
  ShoppingBag,
  Sparkles,
  Star,
  Workflow,
} from "lucide-react";
import { WhatsAppLogo } from "@/features/connections/components/ChannelLogos";
import { cn } from "@/lib/utils";

type Look = { icon?: LucideIcon; letter?: string; className: string };

/**
 * Ícone de cada app e módulo. Marcas de terceiros aparecem como monograma na cor
 * da marca (não usamos os logotipos oficiais); o resto usa ícones do sistema.
 */
const LOOKS: Record<string, Look> = {
  claude: { letter: "C", className: "bg-[#D97757] text-white" },
  chatgpt: { letter: "G", className: "bg-[#10A37F] text-white" },
  gemini: { icon: Sparkles, className: "bg-[#4285F4] text-white" },
  conexa: { letter: "Cx", className: "bg-[#2B59C3] text-white" },
  pipeline: { icon: Filter, className: "bg-primary/10 text-primary" },
  asaas: { letter: "A", className: "bg-[#0030B9] text-white" },
  catalog: { icon: Package, className: "bg-amber-100 text-amber-700" },
  shopify: { icon: ShoppingBag, className: "bg-[#95BF47] text-white" },
  "google-review": { icon: Star, className: "bg-yellow-100 text-yellow-600" },
  agenda: { icon: CalendarDays, className: "bg-sky-100 text-sky-700" },
  "google-calendar": { icon: CalendarDays, className: "bg-[#4285F4] text-white" },
  memed: { icon: Pill, className: "bg-[#00A99D] text-white" },
  "zap-imoveis": { icon: Building2, className: "bg-[#6A2DBC] text-white" },
  "isp-erp": { icon: Server, className: "bg-slate-100 text-slate-700" },
  "google-sheets": { icon: Sheet, className: "bg-[#0F9D58] text-white" },
  omnibees: { icon: Hotel, className: "bg-[#E4002B] text-white" },
  webhooks: { icon: Code2, className: "bg-slate-800 text-white" },
  // Módulos do sistema
  Atendimento: { icon: Headphones, className: "bg-primary/10 text-primary" },
  Vendas: { icon: Filter, className: "bg-emerald-100 text-emerald-700" },
  Agenda: { icon: CalendarDays, className: "bg-sky-100 text-sky-700" },
  Relatórios: { icon: BarChart3, className: "bg-violet-100 text-violet-700" },
  "Agentes de IA": { icon: Bot, className: "bg-orange-100 text-orange-700" },
  Automações: { icon: Workflow, className: "bg-pink-100 text-pink-700" },
};

export function AppIcon({
  code,
  name,
  className,
}: {
  code: string;
  name: string;
  className?: string;
}) {
  const box = cn("flex h-10 w-10 shrink-0 items-center justify-center rounded-lg", className);
  if (code === "whatsapp") {
    return (
      <span className={box} aria-hidden>
        <WhatsAppLogo className="h-10 w-10" />
      </span>
    );
  }
  const look = LOOKS[code];
  if (!look) {
    return (
      <span aria-hidden className={cn(box, "bg-muted text-sm font-semibold text-muted-foreground")}>
        {name.slice(0, 1).toUpperCase()}
      </span>
    );
  }
  const Icon = look.icon;
  return (
    <span aria-hidden className={cn(box, look.className, "text-sm font-bold")}>
      {Icon ? <Icon className="h-5 w-5" /> : look.letter}
    </span>
  );
}
