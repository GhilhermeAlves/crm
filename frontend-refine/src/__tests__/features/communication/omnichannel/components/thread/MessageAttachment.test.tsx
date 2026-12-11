import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { MessageAttachment } from "@/features/communication/omnichannel/components/thread/MessageAttachment";
import { isMediaLabel } from "@/features/communication/omnichannel/utils/media";
import type { MessageMedia } from "@/features/communication/omnichannel/types/omnichannel.types";

const useMessageMedia = vi.hoisted(() => vi.fn());
vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({ useMessageMedia }));

const media = (over: Partial<MessageMedia>): MessageMedia => ({
  fileName: null,
  mimeType: "image/jpeg",
  sizeBytes: 2048,
  status: "STORED",
  ...over,
});
const show = (m: MessageMedia) =>
  render(<MessageAttachment conversationId="c1" messageId="m1" media={m} />);

describe("MessageAttachment", () => {
  beforeEach(() => {
    URL.createObjectURL = vi.fn(() => "blob:x");
    URL.revokeObjectURL = vi.fn();
    useMessageMedia.mockReturnValue({ data: new Blob(["x"]), isError: false, isFetching: false });
  });

  it("mostra a imagem assim que a conversa abre", () => {
    show(media({}));
    expect(useMessageMedia).toHaveBeenCalledWith("c1", "m1", true);
    expect(screen.getByRole("img").getAttribute("src")).toBe("blob:x");
  });

  it("só carrega o áudio quando a pessoa pede", () => {
    useMessageMedia.mockReturnValue({ data: undefined, isError: false, isFetching: false });
    show(media({ mimeType: "audio/ogg; codecs=opus" }));
    expect(useMessageMedia).toHaveBeenLastCalledWith("c1", "m1", false);
    fireEvent.click(screen.getByRole("button", { name: /Ouvir áudio/ }));
    expect(useMessageMedia).toHaveBeenLastCalledWith("c1", "m1", true);
  });

  it("explica quando o arquivo não foi guardado", () => {
    show(media({ status: "NO_SPACE" }));
    expect(screen.getByText(/limite de armazenamento/)).toBeTruthy();
  });

  it("esconde só o texto que é rótulo do arquivo", () => {
    expect(isMediaLabel({ body: "[imageMessage]", media: media({}) })).toBe(true);
    expect(isMediaLabel({ body: "Segue a foto", media: media({}) })).toBe(false);
    expect(isMediaLabel({ body: "[imageMessage]", media: null })).toBe(false);
  });
});
