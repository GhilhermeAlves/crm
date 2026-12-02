import { describe, expect, it, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import { ListPagination } from "@/components/common/ListPagination";

describe("ListPagination", () => {
  it("mostra o tamanho atual mesmo fora da lista padrão", () => {
    render(
      <ListPagination
        page={0}
        pageSize={25}
        totalPages={1}
        totalElements={1}
        onPageChange={vi.fn()}
        onPageSizeChange={vi.fn()}
      />,
    );
    expect(screen.getByRole("combobox", { name: "Linhas por página" }).textContent).toContain("25");
  });
});
