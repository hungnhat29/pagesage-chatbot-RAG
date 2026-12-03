import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { TocTree } from "./TocTree";
import type { TocSection } from "@/lib/types";

const sections: TocSection[] = [
  { id: 1, number: "6", title: "Chapter 6 Stacks, Queues, and Deques", level: 1, pdfPage: 243, printedPage: 225, children: [
    { id: 2, number: "6.1", title: "6.1 Stacks", level: 2, pdfPage: 244, printedPage: 226, children: [
      { id: 3, number: "6.1.1", title: "6.1.1 The Stack Abstract Data Type", level: 3, pdfPage: 245, printedPage: 227, children: [] },
    ] },
  ] },
];

describe("TocTree", () => {
  it("S-01-11: hiện 3 cấp, mỗi mục có 'tr. <trang in>'", () => {
    render(<TocTree sections={sections} selectedId={null} onSelect={() => {}} />);
    expect(screen.getAllByTestId("toc-item")).toHaveLength(3);
    const s61 = screen.getAllByTestId("toc-item").find((el) => el.dataset.number === "6.1")!;
    expect(s61).toHaveAttribute("data-level", "2");
    expect(within(s61).getAllByTestId("toc-page")[0]).toHaveTextContent("tr. 226");
  });

  it("S-01-11: bấm mục gọi onSelect với đúng mục", async () => {
    const onSelect = vi.fn();
    render(<TocTree sections={sections} selectedId={null} onSelect={onSelect} />);
    await userEvent.click(screen.getByRole("button", { name: /6\.1 Stacks/ }));
    expect(onSelect).toHaveBeenCalledWith(expect.objectContaining({ number: "6.1", printedPage: 226 }));
  });
});
