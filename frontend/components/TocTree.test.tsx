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

  it("S-24-31: showIndexState → data-index-state và 'chờ chỉ mục' cho PENDING/PARTIAL; không có khi tắt", () => {
    const withState: TocSection[] = [
      { id: 10, number: "5", title: "Chapter 5", level: 1, pdfPage: 1, printedPage: 1, indexState: "DONE", children: [] },
      { id: 11, number: "6", title: "Chapter 6", level: 1, pdfPage: 2, printedPage: 2, indexState: "PENDING", children: [
        { id: 12, number: "6.1", title: "6.1", level: 2, pdfPage: 3, printedPage: 3, indexState: "NONE", children: [] },
      ] },
      { id: 13, number: "7", title: "Chapter 7", level: 1, pdfPage: 4, printedPage: 4, indexState: "PARTIAL", children: [] },
    ];
    const { rerender } = render(<TocTree sections={withState} selectedId={null} onSelect={() => {}} showIndexState />);
    const items = screen.getAllByTestId("toc-item");
    expect(items.map((el) => el.dataset.indexState)).toEqual(["DONE", "PENDING", "NONE", "PARTIAL"]);
    expect(within(items[0]).queryByTestId("toc-index-pending")).toBeNull();
    expect(within(items[1]).getByTestId("toc-index-pending")).toHaveTextContent("chờ chỉ mục");
    expect(within(items[2]).queryByTestId("toc-index-pending")).toBeNull();
    expect(within(items[3]).getByTestId("toc-index-pending")).toHaveTextContent("chờ chỉ mục");

    rerender(<TocTree sections={withState} selectedId={null} onSelect={() => {}} />);
    expect(screen.queryAllByTestId("toc-index-pending")).toHaveLength(0);
    expect(screen.getAllByTestId("toc-item")[1]).not.toHaveAttribute("data-index-state");
  });
});
