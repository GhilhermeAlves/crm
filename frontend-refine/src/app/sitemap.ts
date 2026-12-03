import type { MetadataRoute } from "next";

import { SPECIALTIES } from "@/lib/marketing/specialties";

const SITE_URL = "https://clin3dpro.cloud";

export default function sitemap(): MetadataRoute.Sitemap {
  return [
    { url: `${SITE_URL}/`, changeFrequency: "weekly", priority: 1 },
    ...SPECIALTIES.map((s) => ({
      url: `${SITE_URL}/para/${s.slug}`,
      changeFrequency: "monthly" as const,
      priority: 0.8,
    })),
    { url: `${SITE_URL}/login`, changeFrequency: "yearly", priority: 0.3 },
  ];
}
