"use client";
import { useEffect, useState } from "react";
import { GENERIC_ERROR } from "@/lib/api";
import type { ResultSection, ResultsData, Verdict } from "@/lib/types";

const VERDICT: Record<Verdict, { text: string; cls: string } | null> = {
  PASS: { text: "Đạt", cls: "tag-success" },
  FAIL: { text: "Không đạt", cls: "tag-conflict" },
  NONE: { text: "Chưa chạy", cls: "tag-neutral" },
  PENDING: { text: "Chờ người chấm", cls: "tag-neutral" },
  DEV: { text: "Chờ tập test", cls: "tag-neutral" },
  INFO: { text: "Tham khảo", cls: "tag-info" },
};

const SAMPLE: Record<ResultSection["id"], string> = {
  align: "US-17 · bộ gold 60 slide",
  discrepancy: "US-18 · ~100 khẳng định (dev 30 / test 70)",
  qa: "US-19 · 50 câu (10 không trả lời được)",
};

/** Kết quả benchmark (US-19 R-19-6) — artboard Results. Đọc tệp tĩnh /eval/results.json. */
export default function ResultsPage() {
  const [data, setData] = useState<ResultsData | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    fetch("/eval/results.json", { cache: "no-store" })
      .then((r) => {
        if (!r.ok) throw new Error(String(r.status));
        return r.json() as Promise<ResultsData>;
      })
      .then(setData)
      .catch(() => setError(GENERIC_ERROR));
  }, []);

  if (error) return <p role="alert" data-testid="page-error" className="notice-error t-body-sm">{error}</p>;
  if (!data) {
    return (
      <div data-testid="results-loading" aria-busy="true" aria-label="Đang tải kết quả" className="flex flex-col gap-md">
        <div className="skeleton h-12 w-1/2" />
        <div className="skeleton h-48" />
        <div className="skeleton h-48" />
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-7">
      <div className="tint flex flex-wrap items-end justify-between gap-md px-6 py-7 sm:px-9 sm:py-8">
        <div className="flex max-w-190 flex-col gap-sm">
          <h1 className="t-display">Kết quả benchmark</h1>
          <p className="t-body">
            Ngưỡng được khóa trong <code className="t-code">eval/thresholds.yaml</code> trước khi chạy và không sửa sau khi thấy kết quả.
            Mỗi lần chạy ghi ngày, commit và cấu hình.
          </p>
        </div>
        <dl data-testid="results-meta" className="grid grid-cols-2 gap-x-md gap-y-1 t-body-sm">
          <dt className="t-label text-muted">Khóa ngày</dt><dd>{data.lockedOn || "—"}</dd>
          <dt className="t-label text-muted">Người khóa</dt><dd>{data.lockedBy || "—"}</dd>
          <dt className="t-label text-muted">Commit</dt><dd className="t-code">{data.commit}</dd>
        </dl>
      </div>

      {data.sections.length === 0 ? (
        <div className="empty-state">
          <p data-testid="results-empty" className="t-body-lg max-w-140">
            Chưa có kết quả benchmark nào. Chạy make eval-align / eval-discrepancy / eval-qa rồi dựng lại trang.
          </p>
        </div>
      ) : (
        data.sections.map((s) => <Section key={s.id} section={s} />)
      )}
    </div>
  );
}

function Section({ section }: { section: ResultSection }) {
  return (
    <section data-testid={`results-${section.id}`} aria-labelledby={`h-${section.id}`} className="tint flex flex-col gap-0 p-0">
      <header className="flex flex-wrap items-baseline justify-between gap-x-md gap-y-sm px-lg pt-5 pb-sm">
        <h2 id={`h-${section.id}`} className="t-h3 text-xl">{section.title}</h2>
        <span className="t-label text-muted">
          {SAMPLE[section.id]}
          {section.date ? ` · Chạy ${section.date} · commit ${section.runCommit}` : " · Chưa chạy"}
        </span>
      </header>
      {/* S-19-R: dưới 640 px mỗi hàng xếp dọc, ô có nhãn cột; header bảng giữ cho trình đọc màn hình. */}
      <div className="surface-solid mx-2 mb-2 sm:overflow-x-auto">
        <table className="w-full border-collapse text-left t-body-sm max-sm:block sm:min-w-160">
          <thead className="max-sm:sr-only">
            <tr className="text-muted">
              <th scope="col" className="px-md py-sm t-label">Chỉ số</th>
              <th scope="col" className="px-md py-sm t-label">Ngưỡng đã khóa</th>
              <th scope="col" className="px-md py-sm t-label">Kết quả</th>
              <th scope="col" className="px-md py-sm t-label">Ghi chú</th>
            </tr>
          </thead>
          <tbody className="max-sm:block">
            {section.rows.map((r) => {
              const v = VERDICT[r.verdict];
              return (
                <tr key={r.metric} className="border-t border-line align-top max-sm:flex max-sm:flex-col max-sm:gap-sm max-sm:px-lg max-sm:py-md">
                  <th scope="row" className="px-md py-3 font-medium text-ink max-sm:p-0">{r.metric}</th>
                  <td className="px-md py-3 max-sm:flex max-sm:gap-md max-sm:p-0">
                    <CellLabel>Ngưỡng đã khóa</CellLabel>
                    <span>{r.threshold}</span>
                  </td>
                  <td className="px-md py-3 max-sm:flex max-sm:gap-md max-sm:p-0">
                    <CellLabel>Kết quả</CellLabel>
                    <span className="flex flex-wrap items-center gap-sm">
                      <span className="t-code">{r.value}</span>
                      {v && <span data-testid="verdict" className={`pill-tag ${v.cls}`}>{v.text}</span>}
                    </span>
                  </td>
                  <td className="px-md py-3 text-muted max-sm:p-0">{r.note}</td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      <p className="px-lg pt-sm pb-5 t-label font-normal text-muted">Mẫu nhỏ — chỉ báo; chênh lệch nhỏ hơn sai số mẫu chưa đủ để kết luận.</p>
    </section>
  );
}

/** Nhãn cột hiện trong ô khi bảng xếp dọc (< 640 px); trình đọc màn hình dùng header bảng. */
function CellLabel({ children }: { children: string }) {
  return <span aria-hidden="true" className="t-label w-28 shrink-0 text-muted sm:hidden">{children}</span>;
}
