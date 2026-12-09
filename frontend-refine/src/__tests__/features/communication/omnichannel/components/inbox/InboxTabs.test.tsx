import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { InboxTabs } from "@/features/communication/omnichannel/components/inbox/InboxTabs";
import { InboxHeader } from "@/features/communication/omnichannel/components/inbox/InboxHeader";

describe("InboxTabs", () => {
  it("mostra as 5 abas com contador e troca de aba", () => {
    const onChange = vi.fn();
    render(
      <InboxTabs
        value="AI"
        counts={{ MINE: 2, PENDING: 1, AI: 4, SNOOZED: 0, RESOLVED: 7 }}
        onChange={onChange}
      />,
    );
    const tabs = screen.getAllByRole("tab");
    expect(tabs.map((t) => t.textContent)).toEqual([
      "Meus2",
      "Pendentes1",
      "Com a IA4",
      "Adiadas0",
      "Resolvidos7",
    ]);
    // Radix troca a aba no mousedown.
    fireEvent.mouseDown(screen.getByRole("tab", { name: /Resolvidos/ }));
    expect(onChange).toHaveBeenCalledWith("RESOLVED");
  });
});

describe("InboxHeader", () => {
  it("mostra o resumo e destaca a fila", () => {
    render(<InboxHeader mine={0} queue={2} withAi={3} />);
    expect(screen.getByTestId("inbox-summary").textContent).toBe(
      "0 com você · 2 na fila · 3 com a IA",
    );
    expect(screen.getByText("2 na fila").className).toContain("orange");
  });
});
