import type { Coverage } from "@/lib/types";

/**
 * Phần đã xử lý được giữ lại khi job hỏng giữa chừng hoặc tạm dừng, và tính năng nào dùng được (R-24-10, S-24-32).
 */
export function IndexCoverage({ coverage }: { coverage: Coverage }) {
  const c = coverage;
  const through = c.indexedThroughPrintedPage != null ? `, liên tục từ đầu sách tới trang ${c.indexedThroughPrintedPage}` : "";
  const summary =
    `Phần đã xử lý được giữ lại: đã tạo chỉ mục ${c.embeddedChunks}/${c.totalChunks} đoạn${through} ` +
    `(${c.chaptersComplete}/${c.chaptersTotal} chương đầy đủ). Bấm Chạy lại/Chạy tiếp ngay sẽ chỉ làm tiếp phần còn thiếu.`;
  const ready = c.features.filter((f) => f.available);
  const waiting = c.features.filter((f) => !f.available);
  return (
    <div data-testid="index-coverage" className="notice-info t-body-sm flex flex-col gap-sm">
      <p>{summary}</p>
      <div data-testid="coverage-features" className="flex flex-col gap-1">
        {ready.length > 0 && (
          <>
            <span className="font-semibold">Dùng được ngay:</span>
            <ul className="flex flex-col gap-0.5 pl-md">
              {ready.map((f) => (
                <li key={f.key} data-testid="coverage-feature" data-key={f.key} data-available="true">
                  {f.label}{f.note ? ` — ${f.note}` : ""}
                </li>
              ))}
            </ul>
          </>
        )}
        {waiting.length > 0 && (
          <>
            <span className="font-semibold">Chưa dùng được:</span>
            <ul className="flex flex-col gap-0.5 pl-md">
              {waiting.map((f) => (
                <li key={f.key} data-testid="coverage-feature" data-key={f.key} data-available="false">
                  {f.label}{f.reason ? ` — ${f.reason}` : ""}
                </li>
              ))}
            </ul>
          </>
        )}
      </div>
    </div>
  );
}
