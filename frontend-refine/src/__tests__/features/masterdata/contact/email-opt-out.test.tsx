import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { EmailOptOutNotice } from "@/features/masterdata/contacts/components/EmailOptOutNotice";

const { mutate } = vi.hoisted(() => ({ mutate: vi.fn() }));

vi.mock("@/features/masterdata/contacts/hooks/useContacts", () => ({
  useUpdateContact: () => ({ mutate, isPending: false }),
}));
vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can: () => true }),
}));

describe("EmailOptOutNotice", () => {
  it("não mostra nada quando o contato recebe e-mails", () => {
    const { container } = render(
      <EmailOptOutNotice companyId="c1" contactId="k1" emailOptOutAt={null} />,
    );
    expect(container.textContent).toBe("");
  });

  it("mostra o selo e volta a receber com emailOptIn", () => {
    render(<EmailOptOutNotice companyId="c1" contactId="k1" emailOptOutAt="2026-12-05T10:00:00" />);
    expect(screen.getByText("Não recebe e-mails desde 05/12")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Voltar a receber" }));
    expect(mutate).toHaveBeenCalledWith({ id: "k1", data: { emailOptIn: true } });
  });
});
