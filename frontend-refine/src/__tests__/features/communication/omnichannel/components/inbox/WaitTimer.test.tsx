import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";
import { WaitTimer } from "@/features/communication/omnichannel/components/inbox/WaitTimer";

describe("WaitTimer", () => {
  const now = new Date("2026-12-09T12:10:00Z");

  it("fica verde até 5 minutos", () => {
    render(<WaitTimer since="2026-12-09T12:05:00Z" now={now} />);
    const el = screen.getByText("5 min");
    expect(el.dataset.late).toBe("false");
  });

  it("fica laranja depois de 5 minutos", () => {
    render(<WaitTimer since="2026-12-09T12:00:00Z" now={now} />);
    const el = screen.getByText("10 min");
    expect(el.dataset.late).toBe("true");
    expect(el.className).toContain("orange");
  });
});
