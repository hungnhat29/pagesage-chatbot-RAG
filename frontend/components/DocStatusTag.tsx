import type { DocumentStatus } from "@/lib/types";

const TAG: Record<DocumentStatus, { cls: string; text: string }> = {
  PROCESSING: { cls: "tag-warning", text: "Đang đọc PDF" },
  PARTIAL: { cls: "tag-info", text: "Dùng được — đang hoàn tất" },
  READY: { cls: "tag-success", text: "Sẵn sàng" },
  FAILED: { cls: "tag-conflict", text: "Lỗi xử lý" },
};

/**
 * Nhãn trạng thái giáo trình dùng chung cho thư viện và trang môn (US-25 S-25-18). PARTIAL kèm độ phủ chỉ mục x %.
 */
export function DocStatusTag({ status, indexPercent }: { status: DocumentStatus | null; indexPercent?: number | null }) {
  if (!status) return <span data-testid="doc-status-tag" className="pill-tag tag-neutral">Trống</span>;
  const t = TAG[status];
  const text = status === "PARTIAL" && indexPercent != null ? `${t.text} ${indexPercent}%` : t.text;
  return <span data-testid="doc-status-tag" className={`pill-tag ${t.cls}`}>{text}</span>;
}
