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
        counts={{ MINE: 2, PENDING: 1, AI: 4, SNOOZED: 0, RESOLVED: 7, ALL: 14 }}
        onChange={onChange}
      />,
    );
    const tabs = screen.getAllByRole("tab");
    expect(tabs.map((t) => t.textContent)).toEqual([
      "Minhas2",
      "Fila1",
      "Léo4",
      "Espera0",
      "Fechadas7",
    ]);
    // O leitor de tela ouve o nome completo.
    expect(tabs.map((t) => t.getAttribute("aria-label"))).toEqual([
      "Minhas: 2",
      "Aguardando: 1",
      "Léo: 4",
      "Em espera: 0",
      "Finalizadas: 7",
    ]);
    // Radix troca a aba no mousedown.
    fireEvent.mouseDown(screen.getByRole("tab", { name: /Finalizadas/ }));
    expect(onChange).toHaveBeenCalledWith("RESOLVED");
  });
});

describe("InboxTabs (Todos)", () => {
  it("mostra a aba Todos só quando ela vem na lista", () => {
    const counts = { MINE: 2, PENDING: 1, AI: 4, SNOOZED: 0, RESOLVED: 7, ALL: 14 };
    const { unmount } = render(<InboxTabs value="MINE" counts={counts} onChange={vi.fn()} />);
    expect(screen.queryByRole("tab", { name: /Todas/ })).toBeNull();
    unmount();

    render(
      <InboxTabs
        value="MINE"
        counts={counts}
        onChange={vi.fn()}
        tabs={["MINE", "PENDING", "AI", "SNOOZED", "RESOLVED", "ALL"]}
      />,
    );
    expect(screen.getByRole("tab", { name: /Todas/ }).textContent).toBe("Todas14");
  });
});

describe("InboxHeader", () => {
  it("mostra o resumo e destaca a fila", () => {
    render(<InboxHeader mine={0} queue={2} withAi={3} />);
    expect(screen.getByTestId("inbox-summary").textContent).toBe(
      "0 suas · 2 aguardando · 3 com o Léo",
    );
    expect(screen.getByText("2 aguardando").className).toContain("orange");
  });
});
