"use client";
import Link from "next/link";
import { useEffect, useRef, useState } from "react";

type Tag = "Môn mẫu" | "Khớp" | "Lệch sách" | "Ngoài danh sách đọc" | "Không có trong sách";
const TAG_CLASS: Record<Tag, string> = {
  "Môn mẫu": "tag-neutral",
  Khớp: "tag-success",
  "Lệch sách": "tag-conflict",
  "Ngoài danh sách đọc": "tag-warning",
  "Không có trong sách": "tag-info",
};

interface Step {
  tl: string;
  eyebrow: string;
  title: string;
  body: React.ReactNode[];
  big: string;
  tag: Tag;
  rows: [string, string][];
  /** Ô đất (tiểu mục) được tô trong minh họa phẳng. */
  focus: number;
}

/** Số liệu lấy từ lượt đo thật 2026-12-06 trên sách Goodrich DSA Java 6th + slide 2A-Stacks / 1-ListDataStructures. */
const STEPS: Step[] = [
  {
    tl: "Tổng quan", eyebrow: "Giáo trình là CHÍNH · slide là PHỤ", title: "Ôn thi từ đúng trang sách, không lạc giữa các slide",
    body: [
      <>Tải giáo trình tiếng Anh và slide của giảng viên. Giấy Ôn Tập gắn từng slide vào <strong className="text-ink">tiểu mục và số trang</strong>, đánh dấu chỗ slide nói khác sách, rồi trả lời câu hỏi tiếng Việt kèm trích dẫn.</>,
      <>Bảng bên cạnh là môn CTDL&amp;GT Java thật đã chạy trên hệ thống: mỗi ô là một tiểu mục của giáo trình, mỗi chấm là một slide.</>,
    ],
    big: "CTDL&GT", tag: "Môn mẫu", focus: -1,
    rows: [["Giáo trình", "738 trang"], ["Tiểu mục có trang", "329 mục"], ["Bộ slide", "2 (42 slide)"], ["Slide có chỗ khác sách (Stacks)", "4"]],
  },
  {
    tl: "Stacks 4", eyebrow: "Bước 1 · Đối chiếu", title: "Stacks 4 nằm ở 6.1.1, trang 227",
    body: [
      <>Slide “Operations on a stack” ứng với mục <em>The Stack Abstract Data Type</em>, nơi sách định nghĩa push, pop, top. Bấm vào là mở đúng trang để đọc bản đầy đủ trong giáo trình, thay vì đoán xem slide lấy từ đâu.</>,
      <>Giảng viên ghi phần đọc ở mức chương. Giấy Ôn Tập đi xuống mức <strong className="text-ink">tiểu mục và trang</strong>.</>,
    ],
    big: "6.1.1", tag: "Khớp", focus: 1,
    rows: [["Slide", "Stacks 4 · Operations on a stack"], ["Tiểu mục", "The Stack Abstract Data Type"], ["Trang", "227"], ["Chương", "6 · Stacks, Queues, and Deques"]],
  },
  {
    tl: "Stacks 10", eyebrow: "Bước 2 · Rà soát lệch", title: "Stacks 10: code trên slide khác sách",
    body: [
      <>Slide tự mở rộng mảng bằng <code className="t-code">grow()</code> thêm 50% khi đầy; giáo trình khi cần mở rộng thì <strong className="text-ink">nhân đôi</strong> dung lượng.</>,
      <>Mỗi chỗ lệch có câu trích nguyên văn của sách và số trang. Bạn chọn ôn theo sách hay theo slide.</>,
    ],
    big: "7.2.2", tag: "Lệch sách", focus: 2,
    rows: [["Slide", "Stacks 10 · Array implementation"], ["Câu sách", "resize(2 ∗ data.length)"], ["Trang", "264"], ["Cần người xác nhận", "Có"]],
  },
  {
    tl: "Stacks 7", eyebrow: "Bước 3 · Ngoài phần đọc", title: "Stacks 7 dẫn tới chương 15",
    body: [
      <>“Reading at home” của bộ slide chỉ ghi 6.1, trang 226. Nhưng slide 7 về bộ nhớ stack lại được sách giải thích ở <strong className="text-ink">15.1.1, trang 688</strong>.</>,
      <>Những mục như vậy được gắn nhãn vàng để bạn biết nên đọc thêm.</>,
    ],
    big: "15.1.1", tag: "Ngoài danh sách đọc", focus: 3,
    rows: [["Slide", "Stacks 7 · Stack in computer memory"], ["Tiểu mục", "Stacks in the Java Virtual Machine"], ["Trang", "688"], ["Danh sách đọc", "6.1; 3.1–3.4"]],
  },
  {
    tl: "Stacks 13", eyebrow: "Bước 4 · Nói thật khi không có", title: "Stacks 13 không có trong sách",
    body: [
      <>Đổi số thập phân sang nhị phân bằng stack chỉ có trên slide. Hệ thống nói rõ là không tìm thấy và <strong className="text-ink">không gắn trích dẫn giả</strong>.</>,
    ],
    big: "—", tag: "Không có trong sách", focus: -2,
    rows: [["Slide", "Stacks 13 · Decimal → binary"], ["Tiểu mục", "Không tìm thấy"], ["Trích dẫn", "Không gắn"]],
  },
  {
    tl: "Lists 7", eyebrow: "Bước 5 · Cả môn học", title: "Bộ Lists cũng được gắn vào sách",
    body: [
      <>Lists 7 ứng với 3.2 <em>Singly Linked Lists</em>, trang 122. Hỏi bằng tiếng Việt về bất kỳ slide nào cũng nhận câu trả lời kèm [mục, trang].</>,
    ],
    big: "3.2", tag: "Khớp", focus: 5,
    rows: [["Slide", "Lists 7 · Singly Linked Lists"], ["Tiểu mục", "Singly Linked Lists"], ["Trang", "122"], ["Chương", "3 · Fundamental Data Structures"]],
  },
];

function FactRows({ rows }: { rows: [string, string][] }) {
  return (
    <dl className="flex flex-col">
      {rows.map(([k, v]) => (
        <div key={k} className="flex justify-between gap-3 border-t border-line py-1.5 t-label">
          <dt className="font-normal text-muted">{k}</dt>
          <dd className="text-right font-bold text-ink">{v}</dd>
        </div>
      ))}
    </dl>
  );
}

const FEATURES = [
  { title: "Slide nào ứng với trang nào", body: "Mỗi slide được gắn vào tiểu mục và số trang của giáo trình, kèm nhãn trong hay ngoài phần đọc." },
  { title: "Chỗ slide khác sách", body: "Hai trích dẫn đặt cạnh nhau, có câu nguyên văn của sách. Bạn quyết định ôn theo bên nào." },
  { title: "Hỏi bằng tiếng Việt", body: "Trả lời luôn kèm [mục, trang]. Không có trong giáo trình thì nói là không có." },
];

/** Landing (US-22 R-22-6) — artboard Landing, KHÔNG canvas 3D: minh họa CSS phẳng (DESIGN.md mục 3D "Dự phòng"). */
export default function LandingPage() {
  const [step, setStep] = useState(0);
  const refs = useRef<(HTMLElement | null)[]>([]);

  useEffect(() => {
    if (typeof IntersectionObserver === "undefined") return;
    const io = new IntersectionObserver(
      (entries) => entries.forEach((e) => {
        if (e.isIntersecting) setStep(Number((e.target as HTMLElement).dataset.step));
      }),
      { threshold: 0.6 },
    );
    refs.current.forEach((el) => el && io.observe(el));
    return () => io.disconnect();
  }, []);

  function go(i: number) {
    setStep(i);
    const reduce = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    refs.current[i]?.scrollIntoView({ behavior: reduce ? "auto" : "smooth", block: "center" });
  }

  const cur = STEPS[step];
  return (
    <div className="flex flex-col gap-2xl">
      <div className="flex flex-col gap-lg lg:flex-row lg:items-start">
        {/* Các bước kể chuyện — dưới lg: `contents` để xếp hero → sân khấu → bước 1–5 (S-22-B) */}
        <div className="contents lg:flex lg:flex-1 lg:flex-col lg:gap-lg">
          {STEPS.map((s, i) => (
            <section
              key={s.tl}
              ref={(el) => { refs.current[i] = el; }}
              data-step={i}
              data-testid="story-step"
              aria-label={`Bước ${i}`}
              className={`flex items-center lg:min-h-150 ${i === 0 ? "" : "order-2 lg:order-none"}`}
            >
              <div className="card flex w-full max-w-120 flex-col gap-3.5 px-7.5 py-7">
                <span className="t-eyebrow">{s.eyebrow}</span>
                {i === 0 ? <h1 className="t-display">{s.title}</h1> : <h2 className="t-h2">{s.title}</h2>}
                {s.body.map((b, k) => <p key={k} className={k === 0 ? "t-body-lg" : "t-body text-muted"}>{b}</p>)}
                {i === 0 && (
                  <div className="flex flex-wrap gap-2.5">
                    <Link href="/courses" className="btn btn-primary">Mở thư viện môn học</Link>
                    <button type="button" className="btn btn-secondary" onClick={() => go(1)}>Xem từng bước</button>
                  </div>
                )}
                {i > 0 && (
                  <div data-testid="step-facts" className="flex flex-col gap-sm border-t border-line pt-3.5 lg:hidden">
                    <div className="flex flex-wrap items-center gap-sm">
                      <span className="t-h3">{s.big}</span>
                      <span className={`pill-tag ${TAG_CLASS[s.tag]}`}>{s.tag}</span>
                    </div>
                    <FactRows rows={s.rows} />
                  </div>
                )}
                {i === STEPS.length - 1 && (
                  <div className="flex flex-wrap gap-2.5">
                    <Link href="/courses" className="btn btn-secondary">Bắt đầu với môn của bạn</Link>
                  </div>
                )}
              </div>
            </section>
          ))}
        </div>

        {/* Sân khấu dính: minh họa phẳng + bảng số liệu + timeline */}
        <aside aria-label="Số liệu của bước đang xem" className="stage order-1 lg:sticky lg:top-24 lg:order-none lg:w-125">
          <div aria-hidden="true" className="stage-art">
            {[0, 1, 2, 3].map((c) => (
              <span key={c} className="stage-chapter" data-active={cur.focus >= 0 && Math.floor(cur.focus / 2) === Math.floor(c / 2) ? "true" : undefined}>
                {[0, 1, 2].map((k) => (
                  <span key={k} className="stage-plot" data-focus={cur.focus === c + k - 1 ? "true" : undefined} />
                ))}
              </span>
            ))}
            {cur.focus === -2 && <span className="stage-ring" />}
          </div>
          <div data-testid="story-stat" aria-live="polite" className="card flex flex-col gap-2.5 px-5.5 py-5">
            <div className="flex flex-wrap items-start justify-between gap-sm">
              <span className="t-stat break-all">{cur.big}</span>
              <span data-testid="story-tag" className={`pill-tag ${TAG_CLASS[cur.tag]}`}>{cur.tag}</span>
            </div>
            <FactRows rows={cur.rows} />
            <span className="border-t border-line pt-sm text-xs text-muted">Số liệu đo thật trên sách Goodrich 6th và slide CSD201 (06/12/2026).</span>
          </div>
          <nav aria-label="Các bước" data-testid="story-timeline" className="card px-md py-3">
            <ol className="flex flex-wrap justify-between gap-1">
              {STEPS.map((s, i) => (
                <li key={s.tl}>
                  <button type="button" className="timeline-step" aria-current={i === step ? "step" : undefined} onClick={() => go(i)}>
                    <span aria-hidden="true" className="timeline-dot" data-state={i === step ? "current" : i < step ? "done" : "todo"} />
                    <span>{s.tl}</span>
                  </button>
                </li>
              ))}
            </ol>
          </nav>
        </aside>
      </div>

      <section aria-labelledby="feat" className="flex flex-col gap-lg">
        <span className="t-eyebrow">Một môn học, ba việc</span>
        <h2 id="feat" className="t-h2">Đọc ít hơn, đúng trang hơn</h2>
        <ul className="grid grid-cols-1 gap-5 md:grid-cols-3">
          {FEATURES.map((f, i) => (
            <li key={f.title} data-testid="feature" className="card flex flex-col gap-sm">
              <span aria-hidden="true" className="icon-tile t-h3">{i + 1}</span>
              <h3 className="t-h3">{f.title}</h3>
              <p className="t-body-sm">{f.body}</p>
            </li>
          ))}
        </ul>
      </section>

      <section className="panel-soft flex flex-wrap items-center justify-between gap-md">
        <div className="flex flex-col gap-1">
          <h2 className="t-h2">Bắt đầu với giáo trình của bạn</h2>
          <p className="t-body">Tạo môn học, tải giáo trình PDF làm nguồn chính và slide .ppt, .pptx, .pdf làm nguồn phụ.</p>
        </div>
        <Link href="/courses" className="btn btn-primary">Tạo môn học</Link>
      </section>
      <p className="t-label font-normal text-muted">Giáo trình và câu hỏi được gửi tới Gemini để xử lý.</p>
    </div>
  );
}
