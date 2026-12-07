"use client";
import Link from "next/link";

import { useParams } from "next/navigation";
import { useCallback, useEffect, useId, useState } from "react";
import { ApiError, FILE_TOO_LARGE, MAX_UPLOAD_BYTES, api, loadErrorMessage } from "@/lib/api";
import type { Course, Coverage, EmbedSkip, Job, Toc, TocSection } from "@/lib/types";
import { formatVnTime } from "@/lib/time";
import { CourseHeader } from "@/components/CourseHeader";
import { CourseTabs } from "@/components/CourseTabs";
import { IndexCoverage } from "@/components/IndexCoverage";
import { DocStatusTag } from "@/components/DocStatusTag";
import { EmbedSkips } from "@/components/EmbedSkips";
import { Loader } from "@/components/Loader";
import { ProgressBar } from "@/components/ProgressBar";
import { ReplaceDialog } from "@/components/ReplaceDialog";
import { TocTree } from "@/components/TocTree";
import { UploadTray } from "@/components/UploadTray";

const POLL_MS = 1500;
/** Job PAUSED: kiểm thưa hơn để thấy job tự chạy tiếp lúc 15:01 (US-24). */
const PAUSED_POLL_MS = 30_000;

const WAIT_TEXT: Record<string, string> = {
  RATE_LIMIT: "Đang chờ hạn mức Gemini (429), hệ thống tự thử lại.",
  OVERLOADED: "Gemini đang quá tải (503), hệ thống tự thử lại.",
};

/** Câu trong document-partial (S-24-19). */
function partialText(job: Job | null): string {
  const done = `đã tạo chỉ mục ${job?.embeddedChunks ?? 0}/${job?.totalChunks ?? 0} đoạn`;
  if (job?.status === "PAUSED" && job.resumeAt) {
    const at = formatVnTime(job.resumeAt);
    const next = job.waitReason === "OVERLOADED"
      ? `Gemini đang quá tải, tự chạy tiếp lúc ${at} (giờ Việt Nam).`
      : `Phần còn lại tự chạy sau khi hạn mức Gemini reset lúc ${at} (giờ Việt Nam).`;
    return `Đang hoàn tất: ${done}. ${next}`;
  }
  if (job && (job.failedChunks ?? 0) > 0) return `Đang hoàn tất: ${job.failedChunks} đoạn chưa tạo được chỉ mục.`;
  return `Đang hoàn tất: ${done}.`;
}

/**
 * Trang môn học: tải giáo trình CHÍNH, tiến độ xử lý, chạy lại, thay thế, mục lục (US-01); tiến độ theo đoạn, lý do chờ,
 * tài liệu PARTIAL + "Chạy tiếp ngay", phần đã giữ lại khi job hỏng giữa chừng (US-24).
 */
export default function CoursePage() {
  const courseId = Number(useParams<{ id: string }>().id);
  const replaceInputId = useId();
  const [course, setCourse] = useState<Course | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [job, setJob] = useState<Job | null>(null);
  const [toc, setToc] = useState<Toc | null>(null);
  const [coverage, setCoverage] = useState<Coverage | null>(null);
  const [selected, setSelected] = useState<TocSection | null>(null);
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [pendingReplace, setPendingReplace] = useState<{ file: File; message: string } | null>(null);
  const [retrying, setRetrying] = useState(false);
  const [skips, setSkips] = useState<EmbedSkip[]>([]);
  const [skipBusy, setSkipBusy] = useState<number | null>(null);

  const loadCourse = useCallback(
    () =>
      api
        .getCourse(courseId)
        .then(async (c) => {
          let doc = c.mainDocument;
          let j: Job | null = null;
          if (doc && doc.status !== "READY" && doc.jobId) {
            j = await api.getJob(doc.jobId);
            setJob(j);
            // job đã xong nhưng thông tin môn đọc trước đó còn cũ → đọc lại một lần
            if (j.status === "DONE") c = await api.getCourse(courseId);
            doc = c.mainDocument;
          }
          // US-24: PARTIAL, hoặc FAILED nhưng đã lưu được đoạn → vẫn mở mục lục + báo phần đã giữ lại
          const kept = doc?.status === "PARTIAL" || (doc?.status === "FAILED" && (j?.totalChunks ?? 0) > 0);
          setCourse(c);
          setToc(doc && (doc.status === "READY" || kept) ? await api.getToc(doc.id) : null);
          setCoverage(doc && kept ? await api.getCoverage(doc.id).catch(() => null) : null);
          // US-25 S-25-17: phần đầu/cuối sách không tạo chỉ mục — chỉ khi tài liệu dùng được
          const usable = doc?.status === "READY" || doc?.status === "PARTIAL";
          setSkips(doc && usable ? await api.getEmbedSkips(doc.id).catch(() => []) : []);
        })
        .catch((e: unknown) => setLoadError(loadErrorMessage(e))),
    [courseId],
  );

  useEffect(() => {
    void loadCourse();
  }, [loadCourse]);

  // Poll tiến độ khi job chưa kết thúc; tiến độ lấy từ DB nên tải lại trang vẫn đúng (S-01-4).
  // PAUSED poll thưa để thấy job tự chạy tiếp (S-24-19).
  useEffect(() => {
    if (!job || (job.status !== "PENDING" && job.status !== "RUNNING" && job.status !== "PAUSED")) return;
    const t = setTimeout(async () => {
      try {
        const next = await api.getJob(job.id);
        setJob(next);
        if (next.status !== job.status && next.status !== "PENDING" && next.status !== "RUNNING") await loadCourse();
      } catch {
        setJob({ ...job }); // thử lại ở lượt sau
      }
    }, job.status === "PAUSED" ? PAUSED_POLL_MS : POLL_MS);
    return () => clearTimeout(t);
  }, [job, loadCourse]);

  async function upload(file: File, replace: boolean) {
    setUploadError(null);
    if (file.size > MAX_UPLOAD_BYTES) {
      setUploadError(FILE_TOO_LARGE);
      return;
    }
    setUploading(true);
    try {
      const r = await api.uploadDocument(courseId, file, replace);
      setToc(null);
      setCoverage(null);
      setSelected(null);
      setJob({ id: r.jobId, documentId: r.documentId, status: "PENDING", progress: 0, stage: null, error: null });
      setCourse(await api.getCourse(courseId));
    } catch (e) {
      const err = e as ApiError;
      if (err.code === "MAIN_EXISTS") setPendingReplace({ file, message: err.message });
      else setUploadError(err.message);
    } finally {
      setUploading(false);
    }
  }

  async function retry(resume = false) {
    if (!job) return;
    setRetrying(true);
    try {
      setJob(await (resume ? api.resumeJob(job.id) : api.retryJob(job.id)));
    } catch (e) {
      setUploadError((e as ApiError).message);
    } finally {
      setRetrying(false);
    }
  }

  /** S-25-17: bật lại (skipped=false) → job tạo chỉ mục chạy lại; "Bỏ qua lại" → skipped=true. */
  async function toggleSkip(sectionId: number, skipped: boolean) {
    const docId = course?.mainDocument?.id;
    if (docId == null) return;
    setSkipBusy(sectionId);
    setUploadError(null);
    try {
      await api.setEmbedSkip(docId, sectionId, skipped);
      await loadCourse();
    } catch (e) {
      setUploadError((e as ApiError).message);
    } finally {
      setSkipBusy(null);
    }
  }

  if (loadError) return <p role="alert" data-testid="page-error" className="notice-error t-body-sm">{loadError}</p>;
  if (!course) {
    return (
      <div data-testid="course-loading" aria-busy="true" aria-label="Đang tải môn học" className="flex flex-col gap-md">
        <div className="skeleton h-12 w-1/2" />
        <div className="skeleton h-11 w-64" />
        <div className="skeleton h-28" />
      </div>
    );
  }

  const doc = course.mainDocument;
  const running = job && (job.status === "PENDING" || job.status === "RUNNING");
  const failed = job?.status === "FAILED" || (!running && doc?.status === "FAILED");
  const ready = !running && !failed && doc?.status === "READY";
  const partial = !running && !failed && doc?.status === "PARTIAL";
  // US-25 S-25-L: PARTIAL vẫn dùng được khi job đang chạy (mục lục + nhãn "Dùng được — đang hoàn tất x%")
  const usable = !failed && (doc?.status === "READY" || doc?.status === "PARTIAL");
  const tagStatus = failed ? "FAILED" : doc?.status === "PARTIAL" ? "PARTIAL" : running ? "PROCESSING" : doc?.status ?? null;
  const progress = job?.progress ?? 0;
  const totalChunks = job?.totalChunks ?? 0;
  const waitText = job?.waitReason ? WAIT_TEXT[job.waitReason] : undefined;
  const showToc = toc && (usable || (failed && totalChunks > 0));
  const showCoverage = coverage && coverage.totalChunks > 0 && (partial || failed);

  return (
    <div className="flex flex-col gap-7">
      <CourseHeader course={course} />
      <CourseTabs courseId={courseId} current="doc" />

      {!doc ? (
        <UploadTray busy={uploading} onFile={(f) => upload(f, false)} />
      ) : (
        <section data-testid="document-card" className="card flex flex-col gap-md px-lg py-5" aria-label="Giáo trình chính">
          <div className="flex flex-wrap items-center justify-between gap-x-7 gap-y-md">
            <div className="flex min-w-0 flex-1 items-center gap-md">
              <span aria-hidden="true" className="book-icon" />
              <div className="flex min-w-0 flex-col gap-1">
                <span className="flex flex-wrap items-center gap-sm">
                  <span data-testid="badge-main" className="pill-tag badge-main">CHÍNH</span>
                  <strong className="t-body-lg break-all font-semibold text-ink">{doc.filename}</strong>
                </span>
                {ready && doc.pageCount != null && <span className="t-body-sm text-muted">{doc.pageCount} trang</span>}
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-2.5">
              <DocStatusTag status={tagStatus} indexPercent={doc.indexPercent} />
              {!running && (
                <>
                  <label htmlFor={replaceInputId} className="btn btn-secondary">
                    {uploading ? <><Loader /> Đang xử lý…</> : "Tải giáo trình khác"}
                  </label>
                  <input
                    id={replaceInputId}
                    type="file"
                    accept="application/pdf,.pdf"
                    aria-label="Tải giáo trình khác"
                    className="sr-only"
                    disabled={uploading}
                    onChange={(e) => {
                      const f = e.target.files?.[0];
                      e.target.value = "";
                      if (f) void upload(f, false);
                    }}
                  />
                </>
              )}
            </div>
          </div>

          {running && (
            <div className="flex flex-col gap-sm">
              <ProgressBar value={progress} label="Tiến độ xử lý giáo trình" testId="job-progress" />
              <p data-testid="job-status" className="t-body-sm text-text" aria-live="polite">
                Đang xử lý giáo trình… {progress}%
              </p>
              {totalChunks > 0 && (
                <p data-testid="job-detail" className="t-body-sm text-muted">
                  Đã tạo chỉ mục {job?.embeddedChunks ?? 0}/{totalChunks} đoạn
                </p>
              )}
              {waitText && (
                <p data-testid="job-wait" className="notice-warning t-body-sm" aria-live="polite">{waitText}</p>
              )}
            </div>
          )}

          {partial && (
            <div className="flex flex-col items-start gap-sm">
              <p data-testid="document-partial" className="notice-info t-body-sm">{partialText(job)}</p>
              {showCoverage && <IndexCoverage coverage={coverage} />}
              {job && (
                <button type="button" data-testid="resume-button" className="btn btn-primary" onClick={() => retry(true)}
                        disabled={retrying}>
                  {retrying ? <><Loader /> Đang xử lý…</> : "Chạy tiếp ngay"}
                </button>
              )}
            </div>
          )}

          {failed && (
            <div className="flex flex-col items-start gap-sm">
              <p role="alert" data-testid="job-error" className="notice-error t-body-sm">
                {job?.error ?? "Có lỗi khi xử lý giáo trình. Bạn bấm Chạy lại."}
              </p>
              {showCoverage && <IndexCoverage coverage={coverage} />}
              {job && (
                <button type="button" className="btn btn-primary" onClick={() => retry()} disabled={retrying}>
                  {retrying ? <><Loader /> Đang xử lý…</> : "Chạy lại"}
                </button>
              )}
            </div>
          )}
        </section>
      )}

      {uploadError && <p role="alert" data-testid="upload-error" className="notice-error t-body-sm">{uploadError}</p>}

      {showToc && (
        <section aria-label="Mục lục giáo trình" className="flex flex-col gap-md">
          {toc.warning && <p data-testid="toc-warning" className="notice-warning t-body-sm">{toc.warning}</p>}
          <div className="flex flex-col items-start gap-lg md:flex-row">
            <div className="card flex w-full shrink-0 flex-col gap-3 px-3 py-4.5 md:w-95">
              <h2 className="t-h3 px-1.5">Mục lục</h2>
              <TocTree sections={toc.sections} selectedId={selected?.id ?? null} onSelect={setSelected}
                       showIndexState={!ready} />
            </div>
            <article data-testid="section-detail" className="card flex w-full min-w-0 flex-1 flex-col gap-md px-xl py-7" aria-live="polite">
              {selected ? (
                <>
                  <span className="t-label font-normal text-muted">Mục đang xem</span>
                  <h3 className="t-h2">{selected.title}</h3>
                  <span className="flex flex-wrap gap-sm">
                    <span className="pill-tag tag-neutral">tr. {selected.printedPage}</span>
                    <span className="pill-tag tag-neutral">trang {selected.pdfPage} của tệp PDF</span>
                  </span>
                  <p className="t-body">
                    Mục này bắt đầu ở <strong className="text-ink">tr. {selected.printedPage}</strong> trong sách in.
                  </p>
                  <Link href={`/courses/${courseId}/qa?section=${selected.id}`} className="btn btn-secondary self-start">Hỏi về mục này</Link>
                </>
              ) : (
                <div className="flex flex-col items-start gap-sm">
                  <h3 className="t-h3">Chọn một mục</h3>
                  <p className="t-body-sm text-muted">Chọn một mục bên trái để xem trang bắt đầu.</p>
                </div>
              )}
            </article>
          </div>
        </section>
      )}

      {usable && <EmbedSkips items={skips} busyId={skipBusy} onToggle={toggleSkip} />}

      {pendingReplace && (
        <ReplaceDialog
          message={pendingReplace.message}
          onKeep={() => setPendingReplace(null)}
          onReplace={() => {
            const f = pendingReplace.file;
            setPendingReplace(null);
            void upload(f, true);
          }}
        />
      )}
    </div>
  );
}
