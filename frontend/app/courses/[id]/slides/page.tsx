"use client";
import { useParams } from "next/navigation";
import { useCallback, useEffect, useId, useState } from "react";
import { ApiError, FILE_TOO_LARGE, MAX_UPLOAD_BYTES, api, loadErrorMessage } from "@/lib/api";
import type { Course, DocumentSummary, Job, SlidesView } from "@/lib/types";
import { CourseHeader } from "@/components/CourseHeader";
import { CourseTabs } from "@/components/CourseTabs";
import { Loader } from "@/components/Loader";
import { ProgressBar } from "@/components/ProgressBar";
import { ReadingListForm } from "@/components/ReadingListForm";

const POLL_MS = 1500;

/** Tài liệu phụ của môn (US-02): tải slide .ppt/.pptx/.pdf, xem chữ trích, danh sách đọc — artboard Course-Slides. */
export default function SlidesPage() {
  const courseId = Number(useParams<{ id: string }>().id);
  const inputId = useId();
  const [course, setCourse] = useState<Course | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [jobs, setJobs] = useState<Record<number, Job>>({});
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [slides, setSlides] = useState<SlidesView | null>(null);
  const [slidesError, setSlidesError] = useState<string | null>(null);

  const decks = course?.secondaryDocuments ?? [];

  const loadCourse = useCallback(
    () =>
      api
        .getCourse(courseId)
        .then(async (c) => {
          setCourse(c);
          // job của bộ đang xử lý (để có %), và của bộ lỗi (để có lý do lỗi)
          const pending = (c.secondaryDocuments ?? []).filter((d) => d.status !== "READY" && d.jobId != null);
          const fetched = await Promise.all(pending.map((d) => api.getJob(d.jobId!).catch(() => null)));
          setJobs((prev) => {
            const next = { ...prev };
            for (const j of fetched) if (j) next[j.documentId] = j;
            return next;
          });
        })
        .catch((e: unknown) => setLoadError(loadErrorMessage(e))),
    [courseId],
  );

  useEffect(() => {
    void loadCourse();
  }, [loadCourse]);

  // Poll các bộ đang xử lý; xong hoặc lỗi thì đọc lại môn (tiến độ lấy từ DB nên tải lại trang vẫn đúng).
  useEffect(() => {
    const running = (course?.secondaryDocuments ?? []).filter((d) => d.status === "PROCESSING" && d.jobId != null);
    if (running.length === 0) return;
    const t = setTimeout(async () => {
      const next = await Promise.all(running.map((d) => api.getJob(d.jobId!).catch(() => null)));
      setJobs((prev) => {
        const merged = { ...prev };
        for (const j of next) if (j) merged[j.documentId] = j;
        return merged;
      });
      if (next.some((j) => j && (j.status === "DONE" || j.status === "FAILED"))) await loadCourse();
      else setCourse((c) => (c ? { ...c } : c));
    }, POLL_MS);
    return () => clearTimeout(t);
  }, [course, loadCourse]);

  function openDeck(id: number) {
    setSelectedId(id);
    setSlides(null);
    setSlidesError(null);
    api.getSlides(id).then(setSlides).catch((e: unknown) => setSlidesError(loadErrorMessage(e)));
  }

  async function upload(file: File) {
    setUploadError(null);
    if (file.size > MAX_UPLOAD_BYTES) {
      setUploadError(FILE_TOO_LARGE);
      return;
    }
    setUploading(true);
    try {
      await api.uploadSlides(courseId, file);
      await loadCourse();
    } catch (e) {
      setUploadError((e as ApiError).message);
    } finally {
      setUploading(false);
    }
  }

  if (loadError) return <p role="alert" data-testid="page-error" className="notice-error t-body-sm">{loadError}</p>;
  if (!course) {
    return (
      <div data-testid="slides-loading" aria-busy="true" aria-label="Đang tải tài liệu phụ" className="flex flex-col gap-md">
        <div className="skeleton h-12 w-1/2" />
        <div className="skeleton h-11 w-80" />
        <div className="flex flex-col gap-lg md:flex-row">
          <div className="skeleton h-64 md:w-95" />
          <div className="skeleton h-64 flex-1" />
        </div>
      </div>
    );
  }

  const selected = decks.find((d) => d.id === selectedId) ?? null;

  return (
    <div className="flex flex-col gap-7">
      <CourseHeader course={course} />
      <CourseTabs courseId={courseId} current="slides" />

      <div className="flex flex-col items-start gap-lg md:flex-row">
        <div className="flex w-full shrink-0 flex-col gap-lg md:w-95">
          <section aria-label="Bộ slide" className="card flex flex-col gap-3.5 p-5">
            <h2 className="t-h3">Tài liệu phụ</h2>
            {decks.length === 0 && (
              <p data-testid="slides-empty" className="t-body-sm text-muted">
                Chưa có slide nào. Tải slide .ppt, .pptx hoặc .pdf của giảng viên làm nguồn PHỤ.
              </p>
            )}
            <ul className="flex flex-col gap-2.5">
              {decks.map((d) => (
                <li key={d.id}>
                  <DeckCard
                    deck={d}
                    job={jobs[d.id] ?? null}
                    selected={d.id === selectedId}
                    onOpen={() => openDeck(d.id)}
                  />
                </li>
              ))}
            </ul>
            <div className="upload-tray flex flex-col items-start gap-sm p-4 text-left">
              <strong className="text-ink">Thêm slide của giảng viên</strong>
              <span className="t-body-sm">
                Nhận .ppt, .pptx, .pdf. Slide là nguồn phụ: dùng để đối chiếu với giáo trình, không thay thế giáo trình.
              </span>
              {uploading ? (
                <span className="btn btn-secondary btn-sm" aria-live="polite" aria-disabled="true">
                  <Loader /> Đang xử lý…
                </span>
              ) : (
                <label htmlFor={inputId} className="btn btn-secondary btn-sm">Chọn tệp</label>
              )}
              <input
                id={inputId}
                type="file"
                accept=".ppt,.pptx,.pdf"
                aria-label="Chọn tệp slide"
                className="sr-only"
                disabled={uploading}
                onChange={(e) => {
                  const f = e.target.files?.[0];
                  e.target.value = "";
                  if (f) void upload(f);
                }}
              />
            </div>
            {uploadError && <p role="alert" data-testid="slide-upload-error" className="notice-error t-body-sm">{uploadError}</p>}
          </section>

          <ReadingListForm courseId={courseId} />
        </div>

        <section
          aria-label={selected ? `Các slide trong ${selected.filename}` : "Các slide"}
          className="card flex w-full min-w-0 flex-1 flex-col gap-md px-lg py-6"
        >
          {!selected ? (
            <div className="flex flex-col gap-sm">
              <h2 className="t-h3">Chữ trích từ slide</h2>
              <p className="t-body-sm text-muted">Chọn một bộ slide đã xử lý xong để xem chữ trích từ từng slide.</p>
            </div>
          ) : (
            <>
              <div className="flex flex-wrap items-center justify-between gap-sm">
                <h2 className="t-h2 break-all">{selected.filename}</h2>
                {selected.pageCount != null && <span className="pill-tag tag-neutral">{selected.pageCount} slide</span>}
              </div>
              {slidesError && <p role="alert" className="notice-error t-body-sm">{slidesError}</p>}
              {!slides && !slidesError && <div aria-busy="true" className="skeleton h-40" />}
              {slides && (
                <ol data-testid="slide-list" className="flex flex-col">
                  {slides.slides.map((s) => (
                    <li
                      key={s.number}
                      data-testid="slide-item"
                      data-number={s.number}
                      className="flex gap-3.5 border-b border-line py-3 last:border-b-0"
                    >
                      <span className="pill-tag tag-neutral h-7 min-w-9 justify-center">{s.number}</span>
                      <span className="flex min-w-0 flex-col gap-1">
                        <strong className="text-ink">{s.title || "(Không có tiêu đề)"}</strong>
                        {s.text ? (
                          <span className="t-body-sm whitespace-pre-line break-words">{s.text}</span>
                        ) : s.hasImage ? (
                          <span className="t-body-sm text-muted">Slide chỉ có hình, không có chữ để trích.</span>
                        ) : null}
                      </span>
                    </li>
                  ))}
                </ol>
              )}
            </>
          )}
        </section>
      </div>
    </div>
  );
}

function DeckCard({ deck, job, selected, onOpen }: { deck: DocumentSummary; job: Job | null; selected: boolean; onOpen: () => void }) {
  const progress = job?.progress ?? 0;
  return (
    <div
      data-testid="deck-card"
      aria-current={selected ? "true" : undefined}
      className={`flex flex-col gap-2.5 rounded-md border p-3.5 ${selected ? "border-accent bg-accent-tint" : "border-line bg-surface"}`}
    >
      <div className="flex items-start justify-between gap-sm">
        <span className="flex min-w-0 flex-col gap-0.5">
          <strong className="break-all text-ink">{deck.filename}</strong>
          <span className="t-body-sm text-muted">
            {deck.status === "READY" ? `${deck.pageCount ?? 0} slide` : deck.status === "FAILED" ? "Lỗi xử lý" : "Đang xử lý"}
          </span>
        </span>
        <span data-testid="badge-secondary" className="pill-tag badge-secondary">PHỤ</span>
      </div>
      {deck.status === "PROCESSING" && (
        <div className="flex flex-col gap-1.5">
          <ProgressBar value={progress} label={`Tiến độ xử lý ${deck.filename}`} testId="deck-progress" />
          <span data-testid="deck-status" className="t-body-sm" aria-live="polite">Đang đọc slide… {progress}%</span>
        </div>
      )}
      {deck.status === "FAILED" && (
        <p role="alert" data-testid="deck-error" className="notice-error t-body-sm">
          {job?.error ?? "Có lỗi khi xử lý bộ slide."}
        </p>
      )}
      {deck.status === "READY" && !selected && (
        <button type="button" className="btn btn-link btn-sm self-start px-0" onClick={onOpen}>Xem slide</button>
      )}
    </div>
  );
}
