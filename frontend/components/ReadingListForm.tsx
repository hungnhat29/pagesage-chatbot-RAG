"use client";
import { useEffect, useState } from "react";
import { ApiError, api } from "@/lib/api";
import { Loader } from "./Loader";

/** Danh sách đọc giảng viên giao (S-02-6, S-02-X): lưu xong tải lại trang vẫn còn. */
export function ReadingListForm({ courseId }: { courseId: number }) {
  const [text, setText] = useState("");
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.getReadingList(courseId).then((r) => setText(r.text)).catch(() => {});
  }, [courseId]);

  async function save(e: React.FormEvent) {
    e.preventDefault();
    setSaving(true);
    setSaved(false);
    setError(null);
    try {
      const r = await api.saveReadingList(courseId, text);
      setText(r.text);
      setSaved(true);
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <form onSubmit={save} data-testid="reading-list" className="card flex flex-col gap-2.5 p-5">
      <label htmlFor="reading-list-input" className="t-h3">Danh sách đọc</label>
      <span className="t-body-sm text-muted">Các mục giảng viên giao đọc. Dùng để gắn nhãn slide trong hay ngoài phần đọc.</span>
      <div className="flex flex-wrap items-center gap-sm">
        <input
          id="reading-list-input"
          data-testid="reading-list-input"
          className="input flex-1 basis-40"
          value={text}
          maxLength={500}
          placeholder="Ví dụ: 6.1; 3.1–3.4"
          aria-invalid={error ? true : undefined}
          onChange={(e) => {
            setText(e.target.value);
            setSaved(false);
          }}
        />
        <button type="submit" className="btn btn-primary" disabled={saving}>
          {saving ? <><Loader /> Đang xử lý…</> : "Lưu"}
        </button>
      </div>
      {saved && <p data-testid="reading-list-saved" className="t-body-sm text-status-success-text" aria-live="polite">Đã lưu.</p>}
      {error && <p role="alert" data-testid="reading-list-error" className="notice-error t-body-sm">{error}</p>}
    </form>
  );
}
