"use client";

import Link from "next/link";
import { useParams, useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
import { ApiError, api, loadErrorMessage } from "@/lib/api";
import type { ChunkView, Course, QaResult, TocSection } from "@/lib/types";
import { CitationChip } from "@/components/CitationChip";
import { CitationDrawer } from "@/components/CitationDrawer";
import { CourseHero } from "@/components/CourseHero";
import { Loader } from "@/components/Loader";

const NO_DOCUMENT = "Môn này chưa có giáo trình đã xử lý xong. Hãy tải giáo trình trước khi hỏi.";
const NOT_FOUND_PREFIX = "Mình không thấy nội dung này trong tài liệu của môn.";
const NO_CITATION = "Câu trả lời này chưa có trích dẫn hợp lệ — bạn nên kiểm tra lại trong giáo trình.";
/** R-25-10: giữ tối đa 20 lượt ở trình duyệt; gửi kèm 3 lượt gần nhất (server cũng chỉ dùng 3). */
const MAX_TURNS = 20;
const HISTORY_TURNS = 3;

interface Turn {
  question: string;
  result?: QaResult;
  error?: string;
}

interface Chat {
  sectionId: number | null;
  turns: Turn[];
}

const storageKey = (courseId: number) => `qa-chat-${courseId}`;

function readChat(courseId: number): Chat {
  try {
    const raw = window.localStorage.getItem(storageKey(courseId));
    const parsed = raw ? (JSON.parse(raw) as Partial<Chat>) : null;
    if (!parsed || !Array.isArray(parsed.turns)) return { sectionId: null, turns: [] };
    const turns = parsed.turns.filter((t): t is Turn => !!t && typeof t.question === "string" && (!!t.result || !!t.error));
    return { sectionId: typeof parsed.sectionId === "number" ? parsed.sectionId : null, turns: turns.slice(-MAX_TURNS) };
  } catch {
    return { sectionId: null, turns: [] };
  }
}

function writeChat(courseId: number, chat: Chat) {
  try {
    const turns = chat.turns.filter((t) => t.result || t.error).slice(-MAX_TURNS);
    window.localStorage.setItem(storageKey(courseId), JSON.stringify({ sectionId: chat.sectionId, turns }));
  } catch {
    // trình duyệt chặn lưu trữ → cuộc trò chuyện chỉ còn trong trang
  }
}

/**
 * Cuộc trò chuyện lưu ở trình duyệt; ?section= (từ "Hỏi về mục này") thắng mục đã lưu. Đọc lúc khởi tạo: lượt render đầu
 * (cả phía server) luôn là khung chờ vì môn học chưa tải, nên không lệch khi hydrate.
 */
function initialChat(courseId: number, param: string | null): Chat {
  if (typeof window === "undefined") return { sectionId: null, turns: [] };
  const stored = readChat(courseId);
  return param && /^\d+$/.test(param) ? { ...stored, sectionId: Number(param) } : stored;
}

function findSection(sections: TocSection[], id: number): TocSection | null {
  for (const s of sections) {
    if (s.id === id) return s;
    const child = findSection(s.children, id);
    if (child) return child;
  }
  return null;
}

/** "6.1 Stacks" — tiêu đề trong mục lục thường đã có số mục. */
function sectionLabel(s: TocSection): string {
  return !s.number || s.title.startsWith(s.number) ? s.title : `${s.number} ${s.title}`;
}

/**
 * Hỏi đáp dạng cuộc trò chuyện (US-11, US-12, US-25 R-25-10): mỗi lượt có câu trả lời và trích dẫn riêng, câu hỏi tiếp
 * gửi kèm các lượt trước; "Hỏi về mục này" (R-25-11) mở trang với mục đã chọn sẵn.
 */
export default function QaPage() {
  const courseId = Number(useParams<{ id: string }>().id);
  const router = useRouter();
  const sectionParam = useSearchParams().get("section");
  const [course, setCourse] = useState<Course | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [question, setQuestion] = useState("");
  const [chat, setChat] = useState<Chat>(() => initialChat(courseId, sectionParam));
  const [resolved, setResolved] = useState<{ id: number; section: TocSection | null } | null>(null);
  const [asking, setAsking] = useState(false);
  const [drawer, setDrawer] = useState<{ chunk: ChunkView | null; loading: boolean; error: string | null } | null>(null);

  useEffect(() => {
    api.getCourse(courseId).then(setCourse).catch((e: unknown) => setLoadError(loadErrorMessage(e)));
  }, [courseId]);

  useEffect(() => {
    writeChat(courseId, chat);
  }, [chat, courseId]);

  // Tìm mục trong mục lục của giáo trình; không có → bỏ chọn, hỏi trên toàn giáo trình.
  const mainId = course?.mainDocument?.id ?? null;
  const wantedSection = chat.sectionId;
  useEffect(() => {
    if (mainId == null || wantedSection == null) return;
    let cancelled = false;
    api.getToc(mainId)
      .then((toc) => {
        if (cancelled) return;
        const found = findSection(toc.sections, wantedSection);
        setResolved({ id: wantedSection, section: found });
        if (!found) setChat((c) => (c.sectionId === wantedSection ? { ...c, sectionId: null } : c));
      })
      .catch(() => {
        if (!cancelled) setResolved({ id: wantedSection, section: null });
      });
    return () => {
      cancelled = true;
    };
  }, [mainId, wantedSection]);
  const section = wantedSection != null && resolved?.id === wantedSection ? resolved.section : null;

  function clearQuery() {
    if (sectionParam != null) router.replace(`/courses/${courseId}/qa`);
  }

  function clearSection() {
    setChat((c) => ({ ...c, sectionId: null }));
    clearQuery();
  }

  function newChat() {
    setChat({ sectionId: null, turns: [] });
    clearQuery();
  }

  function finishLast(patch: Partial<Turn>) {
    setChat((c) => ({ ...c, turns: c.turns.map((t, i) => (i === c.turns.length - 1 ? { ...t, ...patch } : t)) }));
  }

  async function ask(e: React.FormEvent) {
    e.preventDefault();
    const q = question.trim();
    if (!q || asking) return;
    const history = chat.turns
      .filter((t) => t.result)
      .slice(-HISTORY_TURNS)
      .map((t) => ({ question: t.question, answer: t.result!.answer }));
    setAsking(true);
    setChat((c) => ({ ...c, turns: [...c.turns, { question: q }].slice(-MAX_TURNS) }));
    try {
      finishLast({ result: await api.ask(courseId, q, { history, sectionId: section?.id ?? null }) });
      setQuestion("");
    } catch (err) {
      finishLast({ error: (err as ApiError).message });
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

  // R-25-1: giáo trình dùng được khi READY hoặc PARTIAL
  const status = course.mainDocument?.status;
  const usable = status === "READY" || status === "PARTIAL";
  const turns = chat.turns;
  const latest = [...turns].reverse().find((t) => t.result)?.result ?? null;
  const label = section ? sectionLabel(section) : null;

  return (
    <div className="flex flex-col gap-7">
      <CourseHero course={course} courseId={courseId} current="qa" variant="tint" />

      {!usable ? (
        <div data-testid="qa-empty" className="empty-state items-center">
          <p className="t-body-lg max-w-140">{NO_DOCUMENT}</p>
          <Link href={`/courses/${courseId}`} className="btn btn-primary">Về trang giáo trình</Link>
        </div>
      ) : (
        <div className="flex flex-col items-start gap-lg lg:flex-row">
          <section aria-label="Cuộc hỏi đáp" className="flex w-full min-w-0 flex-col gap-md lg:flex-1">
            {/* US-26: bản ghi hỏi đáp trên mặt nội dung gần đặc (surface-solid); ô nhập là kính nổi. */}
            <div data-testid="qa-transcript" className="surface-solid flex flex-col gap-md p-4 sm:p-lg">
              {(section || turns.length > 0) && (
                <div className="flex flex-wrap items-center justify-between gap-sm">
                  {section ? (
                    <span className="flex flex-wrap items-center gap-sm">
                      <span data-testid="qa-section-chip" className="pill-tag tag-info">
                        Đang hỏi về: {label} · tr. {section.printedPage}
                      </span>
                      <button type="button" className="btn btn-link btn-sm px-0" onClick={clearSection}>Bỏ chọn mục</button>
                    </span>
                  ) : <span />}
                  {turns.length > 0 && (
                    <button type="button" data-testid="qa-new-chat" className="btn btn-secondary btn-sm" onClick={newChat}
                            disabled={asking}>
                      Cuộc trò chuyện mới
                    </button>
                  )}
                </div>
              )}

              {turns.length === 0 && (
                <div className="panel-soft flex flex-col gap-sm">
                  <h2 className="t-h3">{label ? `Hỏi về mục ${label} bằng tiếng Việt` : "Hỏi về giáo trình bằng tiếng Việt"}</h2>
                  <p className="t-body-sm">Câu trả lời chỉ dựa trên giáo trình của môn và luôn kèm trích dẫn [mục, tr. trang] bấm mở được đoạn gốc.</p>
                </div>
              )}

              {turns.map((t, i) => (
                <QaTurn key={i} turn={t} pending={asking && i === turns.length - 1} onOpen={openChunk} />
              ))}
            </div>

            <form onSubmit={ask} data-testid="qa-composer" className="glass composer flex flex-col gap-sm p-3">
              <label htmlFor="qa-question" className="sr-only">Câu hỏi của bạn</label>
              <div className="flex flex-wrap items-end gap-sm">
                <textarea
                  id="qa-question"
                  className="input min-h-13 flex-1 basis-90"
                  rows={2}
                  value={question}
                  placeholder={section
                    ? `Hỏi về mục ${section.number ?? label}, ví dụ: Ý chính của mục này là gì?`
                    : "Hỏi bằng tiếng Việt, ví dụ: Stack khác queue thế nào?"}
                  onChange={(e) => setQuestion(e.target.value)}
                />
                <button type="submit" className="btn btn-primary" disabled={!question.trim() || asking}>
                  {asking ? <><Loader /> Đang xử lý…</> : "Hỏi"}
                </button>
              </div>
              <span className="t-label px-1 font-normal text-text">{question.length}/1000 ký tự</span>
            </form>
          </section>

          <aside aria-label="Nguồn đã dùng" className="tint flex w-full flex-col gap-3.5 p-5 lg:w-80 lg:shrink-0">
            <h2 className="t-h3">Nguồn của câu trả lời</h2>
            {latest && latest.citations.length > 0 ? (
              latest.citations.map((c) => (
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

/** Một lượt: câu hỏi, rồi đang xử lý / lỗi / câu trả lời kèm trích dẫn riêng của lượt đó. */
function QaTurn({ turn, pending, onOpen }: { turn: Turn; pending: boolean; onOpen: (id: number) => void }) {
  const result = turn.result;
  const notFound = result?.answer.startsWith(NOT_FOUND_PREFIX) ?? false;
  return (
    <div data-testid="qa-turn" className="flex flex-col gap-md">
      <p data-testid="chat-bubble-user" className="bubble-user t-body">{turn.question}</p>
      {pending && !result && !turn.error && (
        <p data-testid="qa-loading" className="t-body-sm flex items-center gap-sm text-muted" aria-live="polite">
          <Loader /> Mình đang đọc giáo trình…
        </p>
      )}
      {turn.error && <p role="alert" data-testid="qa-error" className="notice-error t-body-sm">{turn.error}</p>}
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
              {result.citations.map((c) => <CitationChip key={c.chunkId} citation={c} onOpen={onOpen} />)}
            </div>
          ) : !notFound ? (
            <p data-testid="qa-no-citation" className="notice-warning t-body-sm">{NO_CITATION}</p>
          ) : null}
          {result.indexNote && <p data-testid="qa-index-note" className="t-body-sm text-muted">{result.indexNote}</p>}
        </article>
      )}
    </div>
  );
}
