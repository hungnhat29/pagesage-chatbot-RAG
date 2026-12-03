import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { CitationChip } from "./CitationChip";

describe("CitationChip", () => {
  it("S-11-4: hiện nhãn [mục, tr. trang] và bấm được", async () => {
    const onOpen = vi.fn();
    render(<CitationChip citation={{ chunkId: 101, section: "6.1", page: 226, role: "MAIN", label: "[6.1, tr. 226]" }} onOpen={onOpen} />);
    await userEvent.click(screen.getByRole("button", { name: "[6.1, tr. 226]" }));
    expect(onOpen).toHaveBeenCalledWith(101);
  });
});
