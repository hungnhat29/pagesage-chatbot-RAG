import type { EmbedSkip } from "@/lib/types";
import { Loader } from "./Loader";

/**
 * Phần đầu/cuối sách không tạo chỉ mục (US-25 S-25-17): vẫn đọc và tìm theo từ khóa được; bật lại từng mục nếu cần.
 * Không có mục nào → không hiện gì.
 */
export function EmbedSkips({ items, busyId, onToggle }: {
  items: EmbedSkip[];
  busyId: number | null;
  onToggle: (sectionId: number, skipped: boolean) => void;
}) {
  if (items.length === 0) return null;
  return (
    <section data-testid="embed-skips" aria-label="Phần không tạo chỉ mục" className="card flex flex-col gap-3 px-lg py-5">
      <h2 className="t-h3">Phần không tạo chỉ mục (vẫn đọc và tìm theo từ khóa được)</h2>
      <ul className="flex flex-col gap-sm">
        {items.map((s) => (
          <li key={s.sectionId} data-testid="embed-skip-item" className="flex flex-wrap items-center justify-between gap-sm">
            <span className="flex flex-wrap items-center gap-sm t-body-sm">
              <span className="text-ink">{s.title}</span>
              <span className="pill-tag tag-neutral">tr. {s.printedPage}</span>
              <span className="text-muted">{s.chunks} đoạn</span>
            </span>
            <button type="button" className="btn btn-secondary btn-sm" disabled={busyId === s.sectionId}
                    onClick={() => onToggle(s.sectionId, !s.skipped)}>
              {busyId === s.sectionId ? <><Loader /> Đang xử lý…</> : s.skipped ? "Tạo chỉ mục cho phần này" : "Bỏ qua lại"}
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
}
