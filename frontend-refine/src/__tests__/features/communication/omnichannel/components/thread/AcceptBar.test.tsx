import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { AcceptBar } from "@/features/communication/omnichannel/components/thread/AcceptBar";
import { OriginMarker } from "@/features/communication/omnichannel/components/thread/OriginMarker";

describe("AcceptBar", () => {
  it("mostra o aviso e chama Aceitar", () => {
    const onAccept = vi.fn();
    render(<AcceptBar onAccept={onAccept} />);
    expect(screen.getByText("Conversa aguardando atendimento")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: /Aceitar/ }));
    expect(onAccept).toHaveBeenCalled();
  });
});

describe("OriginMarker", () => {
  it("mostra atendimento com data e etiqueta", () => {
    render(<OriginMarker origin="FLOW" at="2026-12-09T21:04:00Z" />);
    expect(screen.getByText(/Atendimento · 09\/12\/2026/)).toBeTruthy();
    expect(screen.getByText("Chatbot")).toBeTruthy();
  });
});
