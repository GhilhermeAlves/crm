import { describe, it, expect } from "vitest";
import { placeEvents } from "@/features/communication/omnichannel/utils/timeline";
import type {
  ConversationEvent,
  Message,
} from "@/features/communication/omnichannel/types/omnichannel.types";

const message = (id: string, createdAt: string) => ({ id, createdAt }) as Message;
const event = (id: string, createdAt: string) => ({ id, createdAt }) as ConversationEvent;

describe("placeEvents", () => {
  const messages = [message("m1", "2026-12-10T10:00:00"), message("m2", "2026-12-10T11:00:00")];
  const events = [
    event("antes", "2026-12-10T09:00:00"),
    event("meio", "2026-12-10T10:30:00"),
    event("depois", "2026-12-10T12:00:00"),
  ];

  it("encaixa cada marco na ordem do tempo", () => {
    const { before, after } = placeEvents(messages, events, false);
    expect(before.get("m1")?.map((e) => e.id)).toEqual(["antes"]);
    expect(before.get("m2")?.map((e) => e.id)).toEqual(["meio"]);
    expect(after.map((e) => e.id)).toEqual(["depois"]);
  });

  it("omite marcos anteriores às mensagens carregadas", () => {
    expect(placeEvents(messages, events, true).before.has("m1")).toBe(false);
  });

  it("conversa sem mensagens mostra todos", () => {
    expect(placeEvents([], events, false).after).toHaveLength(3);
  });
});
