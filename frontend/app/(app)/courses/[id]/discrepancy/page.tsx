"use client";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { ApiError, api, loadErrorMessage } from "@/lib/api";
import type { ClaimLabel, Course, DiscrepancyEstimate, DiscrepancyItem, DiscrepancyView } from "@/lib/types";
import { CourseHeader } from "@/components/CourseHeader";
import { CourseTabs } from "@/components/CourseTabs";
import { Loader } from "@/components/Loader";
import { ProgressBar } from "@/components/ProgressBar";

const POLL_MS = 1500;

const LABEL_TEXT: Record<ClaimLabel, string> = {
  CONFLICT: "Lệch sách",
  NOT_FOUND: "Không tìm thấy trong sách",
  CONSISTENT: "Khớp sách",
};
const LABEL_CLASS: Record<ClaimLabel, string> = { CONFLICT: "tag-conflict", NOT_FOUND: "tag-info", CONSISTENT: "tag-success" };
const FILTERS: { key: ClaimLabel | "ALL"; label: string }[] = [
  { key: "CONFLICT", label: "Lệch sách" },
  { key: "NOT_FOUND", label: "Không tìm thấy trong sách" },
  { key: "CONSISTENT", label: "Khớp sách" },
  { key: "ALL", label: "Tất cả" },
];

/** Kiểm tra lệch slide ↔ sách (US-08) — artboard Discrepancy (DESIGN.md v2). */
export default function DiscrepancyPage() {
  const courseId = Number(useParams<{ id: string }>().id);
  const [course, setCourse] = useState<Course | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [deckId, setDeckId] = useState<number | null>(null);
  const [view, setView] = useState<DiscrepancyView | null>(null);
  const [estimate, setEstimate] = useState<DiscrepancyEstimate | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [starting, setStarting] = useState(false);
  const [filter, setFilter] = useState<ClaimLabel | "ALL">("CONFLICT");

  const decks = (course?.secondaryDocuments ?? []).filter((d) => d.status === "READY");

  const load = useCallback(
    (id: number) =>
      Promise.all([api.getDiscrepancies(id), api.getDiscrepancyEstimate(id)])
        .then(([v, e]) => {
          setView(v);
          setEstimate(e);
        })
        .catch((e: unknown) => setActionError(loadErrorMessage(e))),
    [],
  );

  useEffect(() => {
    api
      .getCourse(courseId)
      .then((c) => {
        setCourse(c);
        const first = (c.secondaryDocuments ?? []).find((d) => d.status === "READY");
        if (first) {
          setDeckId(first.id);
          return load(first.id);
        }
      })
      .catch((e: unknown) => setLoadError(loadErrorMessage(e)));
  }, [courseId, load]);

  useEffect(() => {
    if (!view || view.status !== "RUNNING" || deckId == null) return;
    const t = setTimeout(() => {
      api.getDiscrepancies(deckId).then((v) => {
        setView(v);
        if (v.status !== "RUNNING") void api.getDiscrepancyEstimate(deckId).then(setEstimate).catch(() => {});
      }).catch(() => setView((x) => (x ? { ...x } : x)));
    }, POLL_MS);
    return () => clearTimeout(t);
  }, [view, deckId]);

  function pickDeck(id: number) {
    setDeckId(id);
    setView(null);
    setEstimate(null);
    setActionError(null);
    void load(id);
  }

  async function run() {
    if (deckId == null) return;
    setStarting(true);
    setActionError(null);
    try {
      await api.runDiscrepancies(deckId);
      setView(await api.getDiscrepancies(deckId));
    } catch (e) {
      setActionError((e as ApiError).message);
    } finally {
      setStarting(false);
    }
  }

  async function decide(item: DiscrepancyItem, status: DiscrepancyItem["status"], follow?: "BOOK" | "SLIDE") {
    setActionError(null);
    try {
      const updated = await api.decideDiscrepancy(item.id, status, follow);
      setView((v) => {
        if (!v) return v;
        const items = v.items.map((i) => (i.id === updated.id ? updated : i));
        const pending = items.filter((i) => i.label !== "CONSISTENT" && i.status === "PENDING").length;
        return { ...v, items, counts: { ...v.counts, pending } };
      });
    } catch (e) {
      setActionError((e as ApiError).message);
    }
  }

  if (loadError) return <p role="alert" data-testid="page-error" className="notice-error t-body-sm">{loadError}</p>;
  if (!course) {
    return (
      <div data-testid="discrepancy-loading" aria-busy="true" aria-label="Đang tải kiểm tra lệch" className="flex flex-col gap-md">
        <div className="skeleton h-12 w-1/2" />
        <div className="skeleton h-11 w-96" />
        <div className="skeleton h-80" />
      </div>
    );
  }

  const running = view?.status === "RUNNING";
  const items = view?.items ?? [];
  const shown = filter === "ALL" ? items : items.filter((i) => i.label === filter);
  const hasRun = view != null && view.status !== "NONE";

  return (
    <div className="flex flex-col gap-7">
      <CourseHeader course={course} />
      <CourseTabs courseId={courseId} current="discrepancy" badges={{ discrepancy: view?.counts.pending ?? 0 }} />

      {decks.length === 0 ? (
        <div data-testid="discrepancy-no-slides" className="empty-state">
          <p className="t-body-lg max-w-140">Môn chưa có slide. Tải slide ở tab Tài liệu phụ trước.</p>
          <Link href={`/courses/${courseId}/slides`} className="btn btn-primary">Tài liệu phụ</Link>
        </div>
      ) : (
        <section aria-label="Kiểm tra lệch slide với giáo trình" className="flex flex-col gap-md">
          <div className="flex flex-wrap items-end justify-between gap-md">
            <div className="flex max-w-180 flex-col gap-1">
              <h2 className="t-h2">Chỗ slide khác sách</h2>
              <p className="t-body">
                Giáo trình là nguồn chính. Mỗi chỗ lệch đặt hai trích dẫn cạnh nhau; bạn chọn ôn theo bên nào. Nếu đề thi theo slide, hãy hỏi lại giảng viên.
              </p>
            </div>
            {view?.status === "DONE" && (
              <span data-testid="discrepancy-pending" className="t-body-sm font-medium">
                {view.counts.pending} chỗ cần xác nhận
              </span>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-md">
            <div role="group" aria-label="Bộ slide" data-testid="deck-select" className="pill-bar rounded-xl sm:rounded-full">
              {decks.map((d) => (
                <button key={d.id} type="button" aria-pressed={d.id === deckId} className="pill" onClick={() => pickDeck(d.id)}>
                  {d.filename}
                </button>
              ))}
            </div>
            <button
              type="button"
              data-testid="discrepancy-run"
              className="btn btn-primary"
              disabled={running || starting || deckId == null}
              onClick={run}
            >
              {starting ? <><Loader /> Đang xử lý…</> : hasRun ? "Rà soát lại" : "Rà soát"}
            </button>
          </div>

          {estimate && (
            <p data-testid="discrepancy-estimate" className="notice-info t-body-sm">
              {estimate.cachedCalls === 0
                ? `Rà soát ${estimate.contentSlides} slide nội dung cần khoảng ${estimate.calls} lượt gọi Gemini.`
                : `Rà soát ${estimate.contentSlides} slide nội dung cần khoảng ${estimate.calls} lượt gọi Gemini, đã có sẵn ${estimate.cachedCalls} — lần này cần ${estimate.callsNeeded} lượt.`}
            </p>
          )}

          {(actionError || view?.status === "FAILED") && (
            <p role="alert" data-testid="discrepancy-error" className="notice-error t-body-sm">{actionError ?? view?.error}</p>
          )}

          {!view && !actionError && <div aria-busy="true" className="skeleton h-64" />}

          {view?.status === "NONE" && (
            <div className="empty-state">
              <p data-testid="discrepancy-empty" className="t-body-lg max-w-140">
                Chưa rà soát bộ slide này. Bấm Rà soát để tìm chỗ slide nói khác giáo trình.
              </p>
            </div>
          )}

          {running && (
            <div className="card flex flex-col gap-sm">
              <ProgressBar value={view.progress} label="Tiến độ rà soát" testId="discrepancy-progress" />
              <p data-testid="discrepancy-status" className="t-body-sm" aria-live="polite">Đang rà soát… {view.progress}%</p>
            </div>
          )}

          {view && (view.status === "DONE" || view.status === "FAILED") && items.length > 0 && (
            <>
              {view.indexCoverage != null && view.indexCoverage < 100 && (
                <p data-testid="index-partial-banner" className="notice-info t-body-sm">
                  Kết quả này chạy khi chỉ mục mới {view.indexCoverage}%. Bấm Rà soát lại khi giáo trình Sẵn sàng để có kết quả đầy đủ.
                </p>
              )}
              {view.counts.CONFLICT === 0 && (
                <p data-testid="discrepancy-none" className="notice-info t-body-sm">Chưa thấy chỗ nào slide khác sách trong bộ này.</p>
              )}
              <div role="group" aria-label="Lọc theo nhãn" data-testid="label-filter" className="pill-bar rounded-xl sm:rounded-full">
                {FILTERS.map((f) => (
                  <button key={f.key} type="button" aria-pressed={filter === f.key} className="pill" onClick={() => setFilter(f.key)}>
                    {f.label}
                    {f.key !== "ALL" && <span className="opacity-70">{view.counts[f.key]}</span>}
                  </button>
                ))}
              </div>
              <div className="flex flex-col gap-md">
                {shown.map((i) => <ClaimCard key={i.id} item={i} courseId={courseId} onDecide={decide} />)}
                {shown.length === 0 && <p className="t-body-sm text-muted">Không có khẳng định nào mang nhãn này.</p>}
              </div>
            </>
          )}
        </section>
      )}
    </div>
  );
}

function reviewText(i: DiscrepancyItem) {
  if (i.status === "CONFIRMED") return i.follow === "SLIDE" ? "Đã chọn: ôn theo slide" : "Đã chọn: ôn theo sách";
  if (i.status === "REJECTED") return "Đã bác bỏ: không phải lệch";
  return "Cần người xác nhận";
}

function ClaimCard({ item, courseId, onDecide }: {
  item: DiscrepancyItem;
  courseId: number;
  onDecide: (i: DiscrepancyItem, s: DiscrepancyItem["status"], f?: "BOOK" | "SLIDE") => void;
}) {
  const warning = item.label !== "CONSISTENT";
  const title = `Slide ${item.slideNumber} · ${item.slideTitle || "(Không có tiêu đề)"}`;
  return (
    <article data-testid="discrepancy-card" data-label={item.label} data-slide={item.slideNumber} className="card flex flex-col gap-md">
      <header className="flex flex-wrap items-center justify-between gap-x-md gap-y-sm">
        <div className="flex flex-col gap-0.5">
          {warning && (
            <span data-testid="review-state" className="t-label text-muted">{reviewText(item)}</span>
          )}
          <h3 className="t-h3 text-xl">{title}</h3>
        </div>
        <span data-testid="label-tag" className={`pill-tag ${LABEL_CLASS[item.label]}`}>
          {item.indexPartial && item.label === "NOT_FOUND" ? "Chưa thấy — chờ chỉ mục" : LABEL_TEXT[item.label]}
        </span>
      </header>

      <div className="grid grid-cols-1 gap-md md:grid-cols-2">
        <div data-testid="slide-quote" className="quote-box flex flex-col gap-sm">
          <span className="flex items-center gap-sm">
            <span className="pill-tag badge-secondary">PHỤ</span>
            <span className="t-label text-muted">Slide {item.slideNumber}</span>
          </span>
          <p className="t-body">{item.slideQuote ?? item.claim}</p>
        </div>
        <div data-testid="book-quote" className="quote-box flex flex-col gap-sm">
          {item.bookQuote ? (
            <>
              <span className="flex flex-wrap items-center gap-sm">
                <span className="pill-tag badge-main">CHÍNH</span>
                <span className="t-label text-muted">{item.sectionTitle} · tr. {item.page}</span>
              </span>
              <p className="t-body"><mark className="quote-mark">“{item.bookQuote}”</mark></p>
            </>
          ) : (
            <p className="t-body text-muted">Không tìm thấy đoạn tương ứng trong sách.</p>
          )}
        </div>
      </div>

      {item.explanation && <p data-testid="explanation" className="t-body-sm text-muted">{item.explanation}</p>}

      {warning && (
        <div role="group" aria-label={`Quyết định cho ${title}`} className="flex flex-wrap items-center gap-sm">
          <span className="t-label text-muted">Bạn ôn theo</span>
          <button type="button" className="choice" aria-pressed={item.status === "CONFIRMED" && item.follow === "BOOK"}
                  onClick={() => onDecide(item, "CONFIRMED", "BOOK")}>Theo sách</button>
          <button type="button" className="choice" aria-pressed={item.status === "CONFIRMED" && item.follow === "SLIDE"}
                  onClick={() => onDecide(item, "CONFIRMED", "SLIDE")}>Theo slide (giảng viên dặn)</button>
          <button type="button" className="choice" aria-pressed={item.status === "REJECTED"}
                  onClick={() => onDecide(item, "REJECTED")}>Không phải lệch</button>
          <Link href={`/courses/${courseId}/qa`} className="back-link ml-auto t-body-sm">Hỏi thêm về chỗ này</Link>
        </div>
      )}
    </article>
  );
}
