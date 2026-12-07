"use client";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { ApiError, api, loadErrorMessage } from "@/lib/api";
import type { AlignmentSlide, AlignmentView, Course, ScopeLabel } from "@/lib/types";
import { CourseHeader } from "@/components/CourseHeader";
import { CourseTabs } from "@/components/CourseTabs";
import { Loader } from "@/components/Loader";
import { ProgressBar } from "@/components/ProgressBar";

const POLL_MS = 1500;

const LABEL_TEXT: Record<ScopeLabel, string> = {
  IN_LIST: "Trong danh sách đọc",
  OUT_OF_LIST: "Ngoài danh sách đọc",
  NOT_IN_BOOK: "Không có trong sách",
  IN_BOOK: "Có trong sách",
};

const LABEL_CLASS: Record<ScopeLabel, string> = {
  IN_LIST: "tag-success",
  IN_BOOK: "tag-success",
  OUT_OF_LIST: "tag-warning",
  NOT_IN_BOOK: "tag-info",
};

const FILTERS: { key: ScopeLabel | "ALL"; label: string }[] = [
  { key: "ALL", label: "Tất cả" },
  { key: "IN_LIST", label: LABEL_TEXT.IN_LIST },
  { key: "OUT_OF_LIST", label: LABEL_TEXT.OUT_OF_LIST },
  { key: "NOT_IN_BOOK", label: LABEL_TEXT.NOT_IN_BOOK },
];

/** Đối chiếu slide → mục sách (US-06) — artboard Alignment: bảng là cách xem mặc định. */
export default function AlignmentPage() {
  const courseId = Number(useParams<{ id: string }>().id);
  const [course, setCourse] = useState<Course | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [deckId, setDeckId] = useState<number | null>(null);
  const [view, setView] = useState<AlignmentView | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [starting, setStarting] = useState(false);
  const [filter, setFilter] = useState<ScopeLabel | "ALL">("ALL");

  const decks = (course?.secondaryDocuments ?? []).filter((d) => d.status === "READY");

  const loadAlignment = useCallback(
    (id: number) =>
      api
        .getAlignments(id)
        .then(setView)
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
          return loadAlignment(first.id);
        }
      })
      .catch((e: unknown) => setLoadError(loadErrorMessage(e)));
  }, [courseId, loadAlignment]);

  // Poll khi đang chạy: tiến độ lấy từ job trong DB nên tải lại trang vẫn đúng.
  useEffect(() => {
    if (!view || view.status !== "RUNNING" || deckId == null) return;
    const t = setTimeout(() => void loadAlignment(deckId), POLL_MS);
    return () => clearTimeout(t);
  }, [view, deckId, loadAlignment]);

  function pickDeck(id: number) {
    setDeckId(id);
    setView(null);
    setActionError(null);
    setFilter("ALL");
    void loadAlignment(id);
  }

  async function run() {
    if (deckId == null) return;
    setStarting(true);
    setActionError(null);
    try {
      await api.runAlignment(deckId);
      await loadAlignment(deckId);
    } catch (e) {
      setActionError((e as ApiError).message);
    } finally {
      setStarting(false);
    }
  }

  if (loadError) return <p role="alert" data-testid="page-error" className="notice-error t-body-sm">{loadError}</p>;
  if (!course) {
    return (
      <div data-testid="alignment-loading" aria-busy="true" aria-label="Đang tải đối chiếu" className="flex flex-col gap-md">
        <div className="skeleton h-12 w-1/2" />
        <div className="skeleton h-11 w-96" />
        <div className="skeleton h-80" />
      </div>
    );
  }

  const running = view?.status === "RUNNING";
  const slides = view?.status === "DONE" ? view.slides : [];
  const shown = filter === "ALL" ? slides : slides.filter((s) => s.label === filter);

  return (
    <div className="flex flex-col gap-7">
      <CourseHeader course={course} />
      <CourseTabs courseId={courseId} current="alignment" />

      {decks.length === 0 ? (
        <div data-testid="alignment-no-slides" className="empty-state">
          <p className="t-body-lg max-w-140">Môn chưa có slide. Tải slide ở tab Tài liệu phụ trước.</p>
          <Link href={`/courses/${courseId}/slides`} className="btn btn-primary">Tài liệu phụ</Link>
        </div>
      ) : (
        <section aria-label="Đối chiếu slide với giáo trình" className="flex flex-col gap-md">
          <div className="flex flex-wrap items-center justify-between gap-md">
            <div role="group" aria-label="Bộ slide" data-testid="deck-select" className="pill-bar rounded-xl sm:rounded-full">
              {decks.map((d) => (
                <button
                  key={d.id}
                  type="button"
                  aria-pressed={d.id === deckId}
                  className="pill"
                  onClick={() => pickDeck(d.id)}
                >
                  {d.filename}
                </button>
              ))}
            </div>
            <button
              type="button"
              data-testid="align-run"
              className="btn btn-primary"
              disabled={running || starting || deckId == null}
              onClick={run}
            >
              {starting ? <><Loader /> Đang xử lý…</> : view?.status === "FAILED" ? "Chạy lại" : "Chạy đối chiếu"}
            </button>
          </div>

          {actionError && <p role="alert" data-testid="alignment-error" className="notice-error t-body-sm">{actionError}</p>}
          {view?.status === "FAILED" && !actionError && (
            <p role="alert" data-testid="alignment-error" className="notice-error t-body-sm">{view.error}</p>
          )}

          {!view && !actionError && <div aria-busy="true" className="skeleton h-64" />}

          {view?.status === "NONE" && (
            <div className="empty-state">
              <p data-testid="alignment-empty" className="t-body-lg max-w-140">
                Chưa đối chiếu bộ slide này. Bấm Chạy đối chiếu để xem mỗi slide ứng với mục nào trong sách.
              </p>
            </div>
          )}

          {running && (
            <div className="card flex flex-col gap-sm">
              <ProgressBar value={view.progress} label="Tiến độ đối chiếu" testId="alignment-progress" />
              <p data-testid="alignment-status" className="t-body-sm" aria-live="polite">Đang đối chiếu… {view.progress}%</p>
            </div>
          )}

          {view?.status === "DONE" && (
            <>
              {view.indexCoverage != null && view.indexCoverage < 100 && (
                <p data-testid="index-partial-banner" className="notice-info t-body-sm">
                  Kết quả này chạy khi chỉ mục mới {view.indexCoverage}%. Bấm Đối chiếu lại khi giáo trình Sẵn sàng để có kết quả đầy đủ.
                </p>
              )}
              <div className="flex flex-wrap items-center justify-between gap-md">
                <div role="group" aria-label="Lọc theo nhãn" data-testid="label-filter" className="pill-bar rounded-xl sm:rounded-full">
                  {FILTERS.map((f) => (
                    <button
                      key={f.key}
                      type="button"
                      aria-pressed={filter === f.key}
                      className="pill"
                      onClick={() => setFilter(f.key)}
                    >
                      {f.label}
                    </button>
                  ))}
                </div>
                <span className="t-body-sm text-muted">
                  Danh sách đọc: {view.readingList ? <strong className="text-ink">{view.readingList}</strong> : "chưa nhập"}
                </span>
              </div>
              <p className="t-body-sm text-muted">
                {slides.filter((s) => s.content).length} slide nội dung · mục gợi ý do máy đề xuất, xếp theo độ khớp.
              </p>
              <div className="card overflow-x-auto p-0">
                <table data-testid="alignment-table" className="w-full min-w-180 border-collapse text-left t-body-sm">
                  <thead>
                    <tr className="border-b border-line text-muted">
                      <th scope="col" className="px-lg py-3 t-label">Slide</th>
                      <th scope="col" className="px-md py-3 t-label">Tiêu đề slide</th>
                      <th scope="col" className="px-md py-3 t-label">Tiểu mục sách gợi ý</th>
                      <th scope="col" className="px-lg py-3 t-label">Nhãn</th>
                    </tr>
                  </thead>
                  <tbody>
                    {shown.map((s) => <Row key={s.slideId} slide={s} />)}
                  </tbody>
                </table>
                {shown.length === 0 && (
                  <p className="t-body-sm px-lg py-md text-muted">Không có slide nào mang nhãn này.</p>
                )}
              </div>
            </>
          )}
        </section>
      )}
    </div>
  );
}

function Row({ slide }: { slide: AlignmentSlide }) {
  return (
    <tr data-testid="alignment-row" data-number={slide.number} className="border-b border-line align-top last:border-b-0">
      <td className="whitespace-nowrap px-lg py-3.5 font-semibold text-ink">Slide {slide.number}</td>
      <td className="px-md py-3.5 text-ink">{slide.title || "(Không có tiêu đề)"}</td>
      <td className="px-md py-3.5">
        {!slide.content ? (
          <span className="text-muted">Slide không có nội dung chữ</span>
        ) : slide.suggestions.length === 0 ? (
          <span className="text-muted">—</span>
        ) : (
          <ol className="flex flex-col gap-1">
            {slide.suggestions.map((g) => (
              <li key={g.rank} data-testid="suggestion" className={g.rank === 1 ? "font-semibold text-ink" : "text-text"}>
                {g.title} · tr. {g.printedPage}
              </li>
            ))}
          </ol>
        )}
      </td>
      <td className="px-lg py-3.5">
        {slide.indexPending ? (
          <span data-testid="scope-tag" className="pill-tag tag-neutral">chờ chỉ mục</span>
        ) : slide.label && (
          <span data-testid="scope-tag" className={`pill-tag ${LABEL_CLASS[slide.label]}`}>{LABEL_TEXT[slide.label]}</span>
        )}
      </td>
    </tr>
  );
}
