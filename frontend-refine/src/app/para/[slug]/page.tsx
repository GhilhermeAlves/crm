import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { Check } from "lucide-react";

import { ROUTES } from "@/lib/constants";
import { SPECIALTIES, findSpecialty } from "@/lib/marketing/specialties";

const SITE_URL = "https://clin3dpro.cloud";

type Props = { params: { slug: string } };

export const dynamicParams = false;

export function generateStaticParams() {
  return SPECIALTIES.map((s) => ({ slug: s.slug }));
}

export function generateMetadata({ params }: Props): Metadata {
  const s = findSpecialty(params.slug);
  if (!s) return {};
  const path = `/para/${s.slug}`;
  return {
    metadataBase: new URL(SITE_URL),
    title: s.title,
    description: s.description,
    keywords: s.keywords,
    alternates: { canonical: path },
    openGraph: {
      type: "website",
      locale: "pt_BR",
      url: path,
      siteName: "CRM Omnichannel",
      title: s.title,
      description: s.description,
      images: [{ url: "/marketing/dashboard.jpg" }],
    },
    robots: { index: true, follow: true },
  };
}

export default function SpecialtyPage({ params }: Props) {
  const s = findSpecialty(params.slug);
  if (!s) notFound();

  const faqJsonLd = {
    "@context": "https://schema.org",
    "@type": "FAQPage",
    mainEntity: s.faq.map((f) => ({
      "@type": "Question",
      name: f.q,
      acceptedAnswer: { "@type": "Answer", text: f.a },
    })),
  };

  return (
    <main className="h-dvh overflow-y-auto scroll-smooth bg-black text-white">
      <script
        type="application/ld+json"
        dangerouslySetInnerHTML={{ __html: JSON.stringify(faqJsonLd) }}
      />
      <header className="mx-auto flex max-w-6xl items-center justify-between px-6 py-6 text-sm">
        <Link href="/" className="font-medium">
          CRM Omnichannel
        </Link>
        <Link
          href={ROUTES.LOGIN}
          className="rounded-full border border-white/20 px-4 py-2 hover:bg-white/10"
        >
          Entrar
        </Link>
      </header>

      <section className="mx-auto max-w-4xl px-6 pb-16 pt-12 text-center">
        <p className="text-sm uppercase tracking-widest text-white/55">CRM para {s.name}</p>
        <h1 className="mt-4 text-balance text-4xl font-medium leading-tight tracking-tight sm:text-5xl">
          {s.headline}
        </h1>
        <p className="mx-auto mt-6 max-w-2xl text-pretty text-white/70">{s.intro}</p>
        <div className="mt-8 flex flex-wrap justify-center gap-3">
          <Link
            href="/#planos"
            className="rounded-full bg-white px-6 py-3 text-sm font-medium text-black hover:bg-white/90"
          >
            Ver planos
          </Link>
          <Link
            href="/#como-funciona"
            className="rounded-full border border-white/20 px-6 py-3 text-sm hover:bg-white/10"
          >
            Como funciona
          </Link>
        </div>
      </section>

      <section className="border-y border-white/10 bg-white/[0.02]">
        <div className="mx-auto grid max-w-6xl gap-5 px-6 py-20 sm:grid-cols-2 lg:grid-cols-3">
          {s.features.map((f) => (
            <div key={f.title} className="rounded-2xl border border-white/10 p-6">
              <Check className="h-5 w-5 text-white/70" aria-hidden="true" />
              <h2 className="mt-4 text-lg font-medium">{f.title}</h2>
              <p className="mt-2 text-sm text-white/65">{f.text}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="mx-auto max-w-3xl px-6 py-20">
        <h2 className="text-center text-3xl font-medium tracking-tight">Perguntas frequentes</h2>
        <dl className="mt-10 space-y-6">
          {s.faq.map((f) => (
            <div key={f.q} className="border-b border-white/10 pb-6">
              <dt className="font-medium">{f.q}</dt>
              <dd className="mt-2 text-sm text-white/65">{f.a}</dd>
            </div>
          ))}
        </dl>
      </section>

      <footer className="border-t border-white/10 px-6 py-10 text-center text-sm text-white/55">
        <p>Veja também:</p>
        <nav className="mt-3 flex flex-wrap justify-center gap-4">
          {SPECIALTIES.filter((o) => o.slug !== s.slug).map((o) => (
            <Link key={o.slug} href={`/para/${o.slug}`} className="hover:text-white">
              CRM para {o.name}
            </Link>
          ))}
          <Link href="/" className="hover:text-white">
            Página inicial
          </Link>
        </nav>
      </footer>
    </main>
  );
}
