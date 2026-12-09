import { describe, expect, it } from "vitest";
import { measureGray, stabilize } from "@/features/clinical/trichology/utils/imageQuality";

describe("stabilize", () => {
  it("só troca o status depois de duas leituras iguais", () => {
    const first = stabilize(null, null, "OK");
    expect(first.shown).toBeNull();
    const second = stabilize(first.shown, first.pending, "OK");
    expect(second.shown).toBe("OK");
  });

  it("uma leitura isolada diferente não muda o selo", () => {
    const blip = stabilize("OK", null, "BLURRED");
    expect(blip.shown).toBe("OK");
    const back = stabilize(blip.shown, blip.pending, "OK");
    expect(back.shown).toBe("OK");
    expect(back.pending).toBeNull();
  });
});

describe("measureGray", () => {
  it("imagem uniforme clara é desfocada; escura é escura", () => {
    const w = 20;
    const h = 20;
    expect(measureGray(new Uint8ClampedArray(w * h).fill(128), w, h).status).toBe("BLURRED");
    expect(measureGray(new Uint8ClampedArray(w * h).fill(10), w, h).status).toBe("DARK");
  });

  it("padrão com bordas nítidas é OK", () => {
    const w = 20;
    const h = 20;
    const gray = new Uint8ClampedArray(w * h);
    for (let i = 0; i < gray.length; i++) gray[i] = (i + Math.floor(i / w)) % 2 ? 200 : 60;
    expect(measureGray(gray, w, h).status).toBe("OK");
  });
});
