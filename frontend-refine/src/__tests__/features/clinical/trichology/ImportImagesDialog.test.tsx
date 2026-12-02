import { describe, expect, it } from "vitest";
import {
  MAX_IMAGE_BYTES,
  splitImageFiles,
} from "@/features/clinical/trichology/components/ImportImagesDialog";

const file = (name: string, type: string, size = 1000) => {
  const f = new File(["x"], name, { type });
  Object.defineProperty(f, "size", { value: size });
  return f;
};

describe("splitImageFiles", () => {
  it("aceita JPG/PNG/WEBP e recusa outros tipos e arquivos grandes", () => {
    const { accepted, rejected } = splitImageFiles([
      file("a.jpg", "image/jpeg"),
      file("b.png", "image/png"),
      file("c.pdf", "application/pdf"),
      file("d.webp", "image/webp", MAX_IMAGE_BYTES + 1),
    ]);
    expect(accepted.map((f) => f.name)).toEqual(["a.jpg", "b.png"]);
    expect(rejected).toEqual(["c.pdf: use JPG, PNG ou WEBP", "d.webp: maior que 15 MB"]);
  });
});
