import { render, screen } from "@testing-library/react";
import { DocStatusTag } from "./DocStatusTag";

describe("DocStatusTag", () => {
  it.each([
    ["PROCESSING", null, "Đang đọc PDF", "tag-warning"],
    ["PARTIAL", 37, "Dùng được — đang hoàn tất 37%", "tag-info"],
    ["PARTIAL", null, "Dùng được — đang hoàn tất", "tag-info"],
    ["READY", 100, "Sẵn sàng", "tag-success"],
    ["FAILED", null, "Lỗi xử lý", "tag-conflict"],
  ] as const)("S-25-18: %s (%s%%) → %s", (status, percent, text, cls) => {
    render(<DocStatusTag status={status} indexPercent={percent} />);
    const tag = screen.getByTestId("doc-status-tag");
    expect(tag).toHaveTextContent(text);
    expect(tag.textContent).toBe(text);
    expect(tag).toHaveClass("pill-tag", cls);
  });

  it("S-25-18: chưa có giáo trình → Trống", () => {
    render(<DocStatusTag status={null} />);
    expect(screen.getByTestId("doc-status-tag")).toHaveTextContent("Trống");
    expect(screen.getByTestId("doc-status-tag")).toHaveClass("pill-tag", "tag-neutral");
  });
});
