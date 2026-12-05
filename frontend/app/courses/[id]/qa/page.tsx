"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { ApiError, api, loadErrorMessage } from "@/lib/api";
import type { ChunkView, Course, QaResult } from "@/lib/types";
import { CitationChip } from "@/components/CitationChip";
import { CitationDrawer } from "@/components/CitationDrawer";
import { CourseHeader } from "@/components/CourseHeader";
import { CourseTabs } from "@/components/CourseTabs";
import { Loader } from "@/components/Loader";

const NO_DOCUMENT = "Môn này chưa có giáo trình đã xử lý xong. Hãy tải giáo trình trước khi hỏi.";
const NOT_FOUND_PREFIX = "Mình không thấy nội dung này trong tài liệu của môn.";
const NO_CITATION = "Câu trả lời này chưa có trích dẫn hợp lệ — bạn nên kiểm tra lại trong giáo trình.";

/** Hỏi đáp tối giản S1 (US-11): một câu hỏi → câu trả lời có trích dẫn, bấm mở đoạn gốc. */
export default function QaPage() {
  const courseId = Number(useParams<{ id: string }>().id);
  const [course, setCourse] = useState<Course | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [question, setQuestion] = useState("");
  const [asked, setAsked] = useState<string | null>(null);
  const [result, setResult] = useState<QaResult | null>(null);
  const [asking, setAsking] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [drawer, setDrawer] = useState<{ chunk: ChunkView | null; loading: boolean; error: string | null } | null>(null);

  useEffect(() => {
    api.getCourse(courseId).then(setCourse).catch((e: unknown) => setLoadError(loadErrorMessage(e)));
  }, [courseId]);

  async function ask(e: React.FormEvent) {
    e.preventDefault();
    const q = question.trim();
    if (!q || asking) return;
    setAsking(true);
    setError(null);
    setResult(null);
    setAsked(q);
    try {
      setResult(await api.ask(courseId, q));
      setQuestion("");
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setAsking(false);
    }
  }

  async function openChunk(id: number) {
    setDrawer({ chunk: null, loading: true, error: null });
    try {
      setDrawer({ chunk: await api.getChunk(id), loading: false, error: null });
    } catch (err) {
      setDrawer({ chunk: null, loading: false, error: (err as ApiError).message });
    }
  }

  if (loadError) return <p role="alert" data-testid="page-error" className="notice-error t-body-sm">{loadError}</p>;
  if (!course) return <div data-testid="course-loading" aria-busy="true" className="skeleton h-40" />;

  const ready = course.mainDocument?.status === "READY";
  const notFound = result?.answer.startsWith(NOT_FOUND_PREFIX) ?? false;

  return (
    <div className="flex flex-col gap-7">
      <CourseHeader course={course} />
      <CourseTabs courseId={courseId} current="qa" />

      {!ready ? (
        <div data-testid="qa-empty" className="empty-state items-center">
          <p className="t-body-lg max-w-140">{NO_DOCUMENT}</p>
          <Link href={`/courses/${courseId}`} className="btn btn-primary">Về trang giáo trình</Link>
        </div>
      ) : (
        <div className="flex flex-col items-start gap-lg lg:flex-row">
          <section aria-label="Cuộc hỏi đáp" className="flex w-full min-w-0 flex-col gap-md lg:flex-1">
            {!asked && (
              <div className="panel-soft flex flex-col gap-sm">
                <h2 className="t-h3">Hỏi về giáo trình bằng tiếng Việt</h2>
                <p className="t-body-sm">Câu trả lời chỉ dựa trên giáo trình của môn và luôn kèm trích dẫn [mục, tr. trang] bấm mở được đoạn gốc.</p>
              </div>
            )}
            {asked && <p data-testid="chat-bubble-user" className="bubble-user t-body">{asked}</p>}
            {asking && (
              <p data-testid="qa-loading" className="t-body-sm flex items-center gap-sm text-muted" aria-live="polite">
                <Loader /> Mình đang đọc giáo trình…
              </p>
            )}
            {error && <p role="alert" data-testid="qa-error" className="notice-error t-body-sm">{error}</p>}
            {result && (
              <article className="bubble-assistant flex flex-col gap-3">
                {notFound ? (
                  <span className="pill-tag tag-info self-start">Không tìm thấy trong giáo trình</span>
                ) : (
                  <span className="t-label text-muted">Trả lời · dựa trên giáo trình</span>
                )}
                <p data-testid="qa-answer" className="t-body whitespace-pre-line leading-relaxed">{result.answer}</p>
                {result.citations.length > 0 ? (
                  <div className="flex flex-wrap gap-sm" aria-label="Trích dẫn">
                    {result.citations.map((c) => <CitationChip key={c.chunkId} citation={c} onOpen={openChunk} />)}
                  </div>
                ) : !notFound ? (
                  <p data-testid="qa-no-citation" className="notice-warning t-body-sm">{NO_CITATION}</p>
                ) : null}
              </article>
            )}

            <form onSubmit={ask} className="card composer flex flex-col gap-sm p-3">
              <label htmlFor="qa-question" className="sr-only">Câu hỏi của bạn</label>
              <div className="flex flex-wrap items-end gap-sm">
                <textarea
                  id="qa-question"
                  className="input min-h-13 flex-1 basis-90"
                  rows={2}
                  value={question}
                  placeholder="Hỏi bằng tiếng Việt, ví dụ: Stack khác queue thế nào?"
                  onChange={(e) => setQuestion(e.target.value)}
                />
                <button type="submit" className="btn btn-primary" disabled={!question.trim() || asking}>
                  {asking ? <><Loader /> Đang xử lý…</> : "Hỏi"}
                </button>
              </div>
              <span className="t-label px-1 font-normal text-muted">{question.length}/1000 ký tự</span>
            </form>
          </section>

          <aside aria-label="Nguồn đã dùng" className="card flex w-full flex-col gap-3.5 p-5 lg:w-80 lg:shrink-0">
            <h2 className="t-h3">Nguồn của câu trả lời</h2>
            {result && result.citations.length > 0 ? (
              result.citations.map((c) => (
                <div key={c.chunkId} data-testid="source-row" className="source-row">
                  <span className="flex items-center gap-sm">
                    <span data-testid="source-role" className={`pill-tag ${c.role === "MAIN" ? "badge-main" : "badge-secondary"}`}>
                      {c.role === "MAIN" ? "CHÍNH" : "PHỤ"}
                    </span>
                    <strong className="text-ink">
                      {c.section} · {c.role === "MAIN" ? `tr. ${c.page}` : `slide ${c.page}`}
                    </strong>
                  </span>
                  <button type="button" className="btn btn-link btn-sm self-start px-0" onClick={() => openChunk(c.chunkId)}>
                    {c.role === "MAIN" ? "Mở đoạn gốc" : "Mở slide"}
                  </button>
                </div>
              ))
            ) : (
              <p className="t-body-sm text-muted">Nguồn sẽ hiện ở đây sau khi có câu trả lời.</p>
            )}
            <p className="t-label font-normal text-muted">
              Câu hỏi và đoạn giáo trình liên quan được gửi tới Google Gemini để tạo câu trả lời.
            </p>
          </aside>
        </div>
      )}

      {drawer && (
        <CitationDrawer chunk={drawer.chunk} loading={drawer.loading} error={drawer.error} onClose={() => setDrawer(null)} />
      )}
    </div>
  );
}
