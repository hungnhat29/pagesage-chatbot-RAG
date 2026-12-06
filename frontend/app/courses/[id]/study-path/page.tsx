"use client";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { api, loadErrorMessage } from "@/lib/api";
import { pageRange, slideRanges } from "@/lib/ranges";
import type { Course, PathItem, StudyPath } from "@/lib/types";
import { CourseHeader } from "@/components/CourseHeader";
import { CourseTabs } from "@/components/CourseTabs";
import { Loader } from "@/components/Loader";
import { ProgressBar } from "@/components/ProgressBar";

const SAVE_ERROR = "Chưa lưu được tiến độ. Thử lại.";

type RowState = "done" | "current" | "todo";
const STATE_TEXT: Record<RowState, string> = { done: "Đã ôn", current: "Đang ôn", todo: "Chưa ôn" };
const STATE_CLASS: Record<RowState, string> = { done: "tag-success", current: "tag-warning", todo: "tag-neutral" };

function flagText(item: PathItem): string | null {
  if (item.conflicts.length === 0) return null;
  const slides = item.conflicts.map((c) => c.slide).join(", ");
  let tail: string;
  if (item.conflicts.some((c) => c.status === "PENDING")) tail = "cần người xác nhận";
  else if (item.conflicts.every((c) => c.follow === "BOOK")) tail = "đã chọn ôn theo sách";
  else if (item.conflicts.every((c) => c.follow === "SLIDE")) tail = "đã chọn ôn theo slide";
  else tail = "đã xác nhận";
  return `Lệch sách ở slide ${slides} — ${tail}`;
}

function Row({ item, n, inList, current, saving, courseId, onToggle }: {
  item: PathItem; n: number; inList: boolean; current: number | undefined; saving: boolean; courseId: number;
  onToggle: (item: PathItem, done: boolean) => void;
}) {
  const state: RowState = item.done ? "done" : inList && item.sectionId === current ? "current" : "todo";
  const flag = flagText(item);
  return (
    <li
      data-testid="path-item"
      data-number={item.number}
      aria-current={state === "current" ? "step" : undefined}
      className="card path-step flex gap-md p-5"
    >
      <span aria-hidden="true" className="t-h3 min-w-7 text-accent">{n}</span>
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <div className="flex flex-wrap items-center justify-between gap-sm">
          <strong className="t-h3 min-w-0 break-words">{item.title}</strong>
          <span data-testid="path-status" className={`pill-tag ${STATE_CLASS[state]}`}>{STATE_TEXT[state]}</span>
        </div>
        <span data-testid="path-meta" className="t-body-sm text-muted">
          {pageRange(item.pageStart, item.pageEnd)} · Slide {slideRanges(item.slides)}
        </span>
        {flag && (
          <span className="t-body-sm text-ink">
            <span aria-hidden="true">⚠ </span>
            <span data-testid="path-flag">{flag}</span>
          </span>
        )}
        <div className="flex flex-wrap items-center gap-x-md gap-y-1">
          <label className="path-check">
            <input
              type="checkbox"
              data-testid="path-done"
              checked={item.done}
              disabled={saving}
              onChange={(e) => onToggle(item, e.target.checked)}
            />
            Đã ôn
          </label>
          <Link href={`/courses/${courseId}/alignment`} className="back-link t-body-sm">Xem đối chiếu</Link>
          <Link href={`/courses/${courseId}/qa`} className="back-link t-body-sm">Hỏi về mục này</Link>
        </div>
      </div>
    </li>
  );
}

/** Lộ trình ôn theo bộ slide (US-14) — artboard StudyPath (phần danh sách), DESIGN.md v2. */
export default function StudyPathPage() {
  const courseId = Number(useParams<{ id: string }>().id);
  const [course, setCourse] = useState<Course | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [deckId, setDeckId] = useState<number | null>(null);
  const [path, setPath] = useState<StudyPath | null>(null);
  const [saving, setSaving] = useState<number | null>(null);
  const [saveError, setSaveError] = useState<string | null>(null);

  const decks = (course?.secondaryDocuments ?? []).filter((d) => d.status === "READY");

  useEffect(() => {
    api
      .getCourse(courseId)
      .then(async (c) => {
        setCourse(c);
        const first = (c.secondaryDocuments ?? []).find((d) => d.status === "READY");
        if (first) {
          setDeckId(first.id);
          setPath(await api.getStudyPath(courseId, first.id));
        }
      })
      .catch((e: unknown) => setLoadError(loadErrorMessage(e)));
  }, [courseId]);

  function pickDeck(id: number) {
    setDeckId(id);
    setPath(null);
    setSaveError(null);
    api.getStudyPath(courseId, id).then(setPath).catch((e: unknown) => setLoadError(loadErrorMessage(e)));
  }

  function patchDone(sectionId: number, done: boolean) {
    setPath((p) => p && {
      ...p,
      items: p.items.map((i) => (i.sectionId === sectionId ? { ...i, done } : i)),
      outside: p.outside.map((i) => (i.sectionId === sectionId ? { ...i, done } : i)),
    });
  }

  async function toggle(item: PathItem, done: boolean) {
    setSaveError(null);
    setSaving(item.sectionId);
    patchDone(item.sectionId, done);
    try {
      await api.setStudyDone(courseId, item.sectionId, done);
    } catch {
      patchDone(item.sectionId, !done);
      setSaveError(SAVE_ERROR);
    } finally {
      setSaving(null);
    }
  }

  if (loadError) return <p role="alert" data-testid="page-error" className="notice-error t-body-sm">{loadError}</p>;
  if (!course) {
    return (
      <div aria-busy="true" aria-label="Đang tải lộ trình" className="flex flex-col gap-md">
        <div className="skeleton h-12 w-1/2" />
        <div className="skeleton h-11 w-96" />
        <div className="skeleton h-80" />
      </div>
    );
  }

  const items = path?.items ?? [];
  const current = items.find((i) => !i.done)?.sectionId;
  const doneCount = items.filter((i) => i.done).length;
  const empty = path && path.status !== "DONE" ? path.status : null;

  return (
    <div className="flex flex-col gap-7">
      <CourseHeader course={course} />
      <CourseTabs courseId={courseId} current="path" />

      {decks.length === 0 ? (
        <div data-testid="path-empty" className="empty-state">
          <p className="t-body-lg max-w-140">Môn này chưa có slide. Tải slide ở tab Tài liệu phụ để có lộ trình.</p>
          <Link href={`/courses/${courseId}/slides`} className="btn btn-primary">Tài liệu phụ</Link>
        </div>
      ) : (
        <section aria-labelledby="path-title" className="flex flex-col gap-md">
          <div className="flex max-w-180 flex-col gap-1">
            <h2 id="path-title" className="t-h2">Lộ trình ôn</h2>
            <p className="t-body">
              Thứ tự theo giáo trình, mỗi dòng gắn với tiểu mục và trang. Slide chỉ để đối chiếu. Lộ trình suy từ đối chiếu tự động, có thể lệch mục — bấm Xem đối chiếu để kiểm.
            </p>
          </div>

          <div role="group" aria-label="Bộ slide" data-testid="deck-select" className="pill-bar self-start rounded-xl sm:rounded-full">
            {decks.map((d) => (
              <button key={d.id} type="button" aria-pressed={d.id === deckId} className="pill" onClick={() => pickDeck(d.id)}>
                {d.filename}
              </button>
            ))}
          </div>

          {saveError && <p role="alert" data-testid="path-save-error" className="notice-error t-body-sm">{saveError}</p>}

          {!path && (
            <p data-testid="path-loading" aria-busy="true" className="flex items-center gap-sm t-body-sm">
              <Loader /> Đang tải lộ trình…
            </p>
          )}

          {empty && (
            <div data-testid="path-empty" className="empty-state">
              <p className="t-body-lg max-w-140">
                {empty === "NONE" && "Bộ slide này chưa được đối chiếu với giáo trình."}
                {empty === "RUNNING" && "Đang đối chiếu bộ slide này, quay lại khi xong."}
                {empty === "FAILED" && "Đối chiếu bộ slide này bị lỗi."}
              </p>
              <Link href={`/courses/${courseId}/alignment`} className="btn btn-primary">Đối chiếu</Link>
            </div>
          )}

          {path?.status === "DONE" && (
            <>
              {items.length > 0 ? (
                <>
                  <div data-testid="path-progress" className="flex flex-col gap-sm">
                    <span className="t-body-sm font-medium" aria-live="polite">Đã ôn {doneCount}/{items.length} mục trong phần đọc</span>
                    <ProgressBar value={(doneCount / items.length) * 100} label="Tiến độ ôn phần đọc" />
                  </div>
                  <ol data-testid="path-list" className="flex flex-col gap-3">
                    {items.map((it, i) => <Row key={it.sectionId} item={it} n={i + 1} inList current={current} saving={saving === it.sectionId} courseId={courseId} onToggle={(x, d) => void toggle(x, d)} />)}
                  </ol>
                </>
              ) : path.outside.length === 0 && (
                <div data-testid="path-empty" className="empty-state">
                  <p className="t-body-lg max-w-140">Không slide nào của bộ này ứng với giáo trình.</p>
                </div>
              )}

              {path.outside.length > 0 && (
                <div data-testid="path-outside" className="panel-soft flex flex-col gap-md px-md sm:px-8">
                  <strong className="t-h3">Ngoài phần đọc, nên xem nếu còn thời gian</strong>
                  <ol className="flex flex-col gap-3">
                    {path.outside.map((it, i) => <Row key={it.sectionId} item={it} n={i + 1} inList={false} current={current} saving={saving === it.sectionId} courseId={courseId} onToggle={(x, d) => void toggle(x, d)} />)}
                  </ol>
                </div>
              )}

              {path.notInBook.length > 0 && (
                <p data-testid="path-not-in-book" className="notice-info t-body-sm">
                  Chỉ có trên slide (không có trong sách): slide {path.notInBook.join(", ")}
                </p>
              )}
            </>
          )}
        </section>
      )}
    </div>
  );
}
