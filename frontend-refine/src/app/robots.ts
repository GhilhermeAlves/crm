import type { MetadataRoute } from "next";

const SITE_URL = "https://clin3dpro.cloud";

/** Só a apresentação é pública para buscadores; o restante exige sessão. */
export default function robots(): MetadataRoute.Robots {
  return {
    rules: [
      {
        userAgent: "*",
        allow: ["/", "/apresentacao", "/marketing/", "/para/"],
        disallow: [
          "/api/",
          "/auth/",
          "/cadastro/",
          "/f/",
          "/convite/",
          "/convite-empresa/",
          "/verificar-relatorio/",
        ],
      },
    ],
    sitemap: `${SITE_URL}/sitemap.xml`,
    host: SITE_URL,
  };
}
