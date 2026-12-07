"use client";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { ApiError, api, loadErrorMessage } from "@/lib/api";
import type { Course, DocumentSummary } from "@/lib/types";
import { Loader } from "@/components/Loader";

/** Thư viện môn học (US-01: S-01-1, S-01-E, S-01-L, S-01-X) — artboard Main (DESIGN.md v2). */
export default function LibraryPage() {
  const router = useRouter();
  const [courses, setCourses] = useState<Course[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [name, setName] = useState("");
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  useEffect(() => {
    api.listCourses().then(setCourses).catch((e: unknown) => setLoadError(loadErrorMessage(e)));
  }, []);

  async function create(e: React.FormEvent) {
    e.preventDefault();
    if (!name.trim()) return;
    setCreating(true);
    setCreateError(null);
    try {
      const c = await api.createCourse(name.trim());
      router.push(`/courses/${c.id}`);
    } catch (err) {
      setCreateError((err as ApiError).message);
      setCreating(false);
    }
  }

  return (
    <div className="flex flex-col gap-7">
      <section className="flex flex-wrap items-end justify-between gap-lg">
        <div className="flex max-w-160 flex-col gap-2.5">
          <span className="t-eyebrow">Thư viện</span>
          <h1 className="t-display">Thư viện môn học</h1>
          <p className="t-body-lg">
            Mỗi môn có một giáo trình <strong className="text-ink">CHÍNH</strong> làm nguồn sự thật để ôn và hỏi đáp.
          </p>
        </div>
        <form
          onSubmit={create}
          className="card flex w-full flex-wrap items-end gap-2.5 p-3.5 sm:w-auto"
          data-testid="course-create-form"
        >
          <span className="flex flex-1 flex-col gap-1.5 sm:w-70 sm:flex-none">
            <label htmlFor="course-name" className="t-label text-muted">Tên môn học</label>
            <input
              id="course-name"
              className="input"
              value={name}
              maxLength={200}
              placeholder="Ví dụ: CTDL&GT Java"
              aria-invalid={createError ? true : undefined}
              onChange={(e) => setName(e.target.value)}
            />
          </span>
          <button type="submit" className="btn btn-primary" disabled={!name.trim() || creating}>
            {creating ? <><Loader /> Đang xử lý…</> : "Tạo môn học"}
          </button>
        </form>
      </section>

      {createError && <p role="alert" data-testid="course-error" className="notice-error t-body-sm">{createError}</p>}

      {loadError ? (
        <p role="alert" data-testid="page-error" className="notice-error t-body-sm">{loadError}</p>
      ) : courses === null ? (
        <div data-testid="library-loading" aria-busy="true" aria-label="Đang tải danh sách môn" className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {[0, 1, 2].map((i) => <div key={i} className="skeleton h-72" />)}
        </div>
      ) : courses.length === 0 ? (
        <div className="empty-state">
          <span aria-hidden="true" className="book-icon" />
          <p data-testid="library-empty" className="t-body-lg max-w-120">
            Bàn học còn trống. Tải giáo trình đầu tiên để bắt đầu.
          </p>
        </div>
      ) : (
        <ul aria-label="Danh sách môn học" className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {courses.map((c) => (
            <li key={c.id} className="flex">
              <Link href={`/courses/${c.id}`} data-testid="course-card" className="card card-link flex w-full flex-col gap-3.5 p-5.5">
                <span aria-hidden="true" className="cover-art" data-empty={c.mainDocument ? undefined : "true"}>
                  <span className="book" />
                  <span className="page" />
                  <span className="slide-a" />
                  <span className="slide-b" />
                </span>
                <span className="flex items-center justify-between gap-sm">
                  <span className="t-h3 text-xl">{c.name}</span>
                  <StatusTag doc={c.mainDocument} />
                </span>
                <span className="t-body-sm flex items-center gap-sm">
                  <span className="pill-tag badge-main">CHÍNH</span>
                  {c.mainDocument ? (
                    <span className="truncate">
                      {c.mainDocument.filename}
                      {c.mainDocument.pageCount != null && ` · ${c.mainDocument.pageCount} trang`}
                    </span>
                  ) : "Chưa có giáo trình"}
                </span>
                <span className="btn btn-secondary btn-sm mt-auto self-start">Mở môn học</span>
              </Link>
            </li>
          ))}
        </ul>
      )}

      <section className="panel-soft flex flex-col gap-4.5" aria-labelledby="steps-title">
        <h2 id="steps-title" className="t-h2">Ba bước ôn một môn</h2>
        <ol className="grid grid-cols-1 gap-5 md:grid-cols-3">
          {STEPS.map((s, i) => (
            <li key={s.title} className="flex items-start gap-3.5">
              <span aria-hidden="true" className="icon-tile t-h3 text-accent">{i + 1}</span>
              <span className="flex flex-col gap-0.5">
                <strong className="text-ink">{s.title}</strong>
                <span className="t-body-sm">{s.body}</span>
              </span>
            </li>
          ))}
        </ol>
      </section>
      <p className="t-label font-normal text-muted">Giáo trình và câu hỏi được gửi tới Gemini để xử lý.</p>
    </div>
  );
}

const STEPS = [
  { title: "Tải giáo trình", body: "Giáo trình PDF tiếng Anh làm nguồn CHÍNH; hệ thống dựng mục lục có số trang in." },
  { title: "Đọc theo mục lục", body: "Chọn tiểu mục để biết nó bắt đầu ở trang nào trong sách." },
  { title: "Hỏi và ôn", body: "Hỏi bằng tiếng Việt, nhận trả lời kèm [mục, trang] bấm mở được đoạn gốc." },
];

function StatusTag({ doc }: { doc: DocumentSummary | null }) {
  if (!doc) return <span className="pill-tag tag-neutral">Trống</span>;
  if (doc.status === "READY") return <span className="pill-tag tag-success">Sẵn sàng</span>;
  if (doc.status === "FAILED") return <span className="pill-tag tag-conflict">Lỗi xử lý</span>;
  if (doc.status === "PARTIAL") return <span className="pill-tag tag-info">Đang hoàn tất</span>;
  return <span className="pill-tag tag-warning">Đang xử lý</span>;
}
