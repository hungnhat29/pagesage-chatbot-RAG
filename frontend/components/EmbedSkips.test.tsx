import { fireEvent, render, screen, within } from "@testing-library/react";
import { vi } from "vitest";
import { EmbedSkips } from "./EmbedSkips";
import type { EmbedSkip } from "@/lib/types";

const items: EmbedSkip[] = [
  { sectionId: 901, title: "Preface to the Sixth Edition", printedPage: 5, chunks: 3, skipped: true },
  { sectionId: 904, title: "Index", printedPage: 719, chunks: 12, skipped: false },
];

describe("EmbedSkips", () => {
  it("S-25-17: tiêu đề + mỗi mục có tiêu đề, tr. N, N đoạn và nút theo trạng thái", () => {
    const onToggle = vi.fn();
    render(<EmbedSkips items={items} busyId={null} onToggle={onToggle} />);
    const block = screen.getByTestId("embed-skips");
    expect(block).toHaveClass("card");
    expect(block).toHaveTextContent("Phần không tạo chỉ mục (vẫn đọc và tìm theo từ khóa được)");
    const rows = screen.getAllByTestId("embed-skip-item");
    expect(rows).toHaveLength(2);
    expect(rows[0]).toHaveTextContent("Preface to the Sixth Edition");
    expect(rows[0]).toHaveTextContent("tr. 5");
    expect(rows[0]).toHaveTextContent("3 đoạn");
    const enable = within(rows[0]).getByRole("button", { name: "Tạo chỉ mục cho phần này" });
    expect(enable).toHaveClass("btn", "btn-secondary", "btn-sm");
    fireEvent.click(enable);
    expect(onToggle).toHaveBeenCalledWith(901, false);
    fireEvent.click(within(rows[1]).getByRole("button", { name: "Bỏ qua lại" }));
    expect(onToggle).toHaveBeenCalledWith(904, true);
  });

  it("S-25-17: đang gửi → nút của mục đó bị vô hiệu", () => {
    render(<EmbedSkips items={items} busyId={901} onToggle={() => {}} />);
    expect(within(screen.getAllByTestId("embed-skip-item")[0]).getByRole("button")).toBeDisabled();
    expect(within(screen.getAllByTestId("embed-skip-item")[1]).getByRole("button")).toBeEnabled();
  });

  it("S-25-E: không có mục nào bị bỏ → không hiện khối", () => {
    const { container } = render(<EmbedSkips items={[]} busyId={null} onToggle={() => {}} />);
    expect(screen.queryByTestId("embed-skips")).toBeNull();
    expect(container).toBeEmptyDOMElement();
  });
});
