import { render, screen, within } from "@testing-library/react";
import { IndexCoverage } from "./IndexCoverage";
import type { Coverage } from "@/lib/types";

const REASON = "Cần chỉ mục đầy đủ — tự mở khi tạo chỉ mục xong.";
const coverage: Coverage = {
  documentId: 11, status: "PARTIAL", embeddedChunks: 433, totalChunks: 864, failedChunks: 0,
  indexedThroughPrintedPage: 226, lastPrintedPage: 720, chaptersComplete: 5, chaptersTotal: 22,
  features: [
    { key: "TOC", label: "Mục lục và trang của từng tiểu mục", available: true, reason: null },
    { key: "QA", label: "Hỏi đáp có trích dẫn", available: false, reason: REASON },
    { key: "ALIGN", label: "Đối chiếu slide ↔ sách", available: false, reason: REASON },
    { key: "DISCREPANCY", label: "Rà soát chỗ slide lệch sách", available: false, reason: REASON },
    { key: "STUDY_PATH", label: "Lộ trình ôn", available: false, reason: REASON },
  ],
};

describe("IndexCoverage", () => {
  it("S-24-32: câu tóm tắt phần đã giữ lại + 2 nhóm tính năng", () => {
    render(<IndexCoverage coverage={coverage} />);
    expect(screen.getByTestId("index-coverage")).toHaveTextContent(
      "Phần đã xử lý được giữ lại: đã tạo chỉ mục 433/864 đoạn, liên tục từ đầu sách tới trang 226 (5/22 chương đầy đủ). " +
        "Bấm Chạy lại/Chạy tiếp ngay sẽ chỉ làm tiếp phần còn thiếu.");
    const items = screen.getAllByTestId("coverage-feature");
    expect(items.map((el) => [el.dataset.key, el.dataset.available])).toEqual([
      ["TOC", "true"], ["QA", "false"], ["ALIGN", "false"], ["DISCREPANCY", "false"], ["STUDY_PATH", "false"],
    ]);
    const list = screen.getByTestId("coverage-features");
    expect(list).toHaveTextContent("Dùng được ngay:");
    expect(list).toHaveTextContent("Chưa dùng được:");
    expect(within(items[1]).getByText(REASON, { exact: false })).toBeInTheDocument();
  });

  it("S-24-32: indexedThroughPrintedPage null → bỏ vế 'liên tục…'", () => {
    render(<IndexCoverage coverage={{ ...coverage, indexedThroughPrintedPage: null }} />);
    expect(screen.getByTestId("index-coverage")).toHaveTextContent(
      "Phần đã xử lý được giữ lại: đã tạo chỉ mục 433/864 đoạn (5/22 chương đầy đủ). " +
        "Bấm Chạy lại/Chạy tiếp ngay sẽ chỉ làm tiếp phần còn thiếu.");
  });

  it("READY: mọi tính năng dùng được → không có nhóm 'Chưa dùng được:'", () => {
    const ready: Coverage = { ...coverage, status: "READY", features: coverage.features.map((f) => ({ ...f, available: true, reason: null })) };
    render(<IndexCoverage coverage={ready} />);
    expect(screen.getByTestId("coverage-features")).not.toHaveTextContent("Chưa dùng được:");
  });

  it("US-25 (plan): tính năng dùng được có note → hiện sau nhãn", () => {
    const NOTE = "Kết quả có thể chưa đầy đủ khi chỉ mục chưa xong.";
    render(<IndexCoverage coverage={{ ...coverage, features: coverage.features.map((f) =>
      f.key === "TOC" ? f : { ...f, available: true, reason: null, note: NOTE }) }} />);
    const items = screen.getAllByTestId("coverage-feature");
    expect(items.every((el) => el.dataset.available === "true")).toBe(true);
    expect(items[1]).toHaveTextContent(`Hỏi đáp có trích dẫn — ${NOTE}`);
    expect(items[0].textContent).toBe("Mục lục và trang của từng tiểu mục");
    expect(screen.getByTestId("coverage-features")).not.toHaveTextContent("Chưa dùng được:");
  });
});
