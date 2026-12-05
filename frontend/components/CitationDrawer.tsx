"use client";
import { useEffect, useRef } from "react";
import type { ChunkView } from "@/lib/types";
import { Loader } from "./Loader";

interface Props {
  chunk: ChunkView | null;
  loading: boolean;
  error: string | null;
  onClose: () => void;
}

/** Ngăn đoạn gốc trượt từ phải — S-11-4. */
export function CitationDrawer({ chunk, loading, error, onClose }: Props) {
  const closeRef = useRef<HTMLButtonElement>(null);
  useEffect(() => closeRef.current?.focus(), []);
  return (
    <aside
      role="dialog"
      aria-label={chunk?.role === "SECONDARY" ? "Slide gốc" : "Đoạn gốc trong giáo trình"}
      data-testid="citation-drawer"
      className="drawer flex flex-col gap-md"
      onKeyDown={(e) => e.key === "Escape" && onClose()}
    >
      <div className="flex items-center justify-between gap-sm">
        <h2 className="t-h3">Đoạn gốc</h2>
        <button ref={closeRef} type="button" className="btn btn-secondary btn-sm" onClick={onClose}>Đóng</button>
      </div>
      {loading && <p className="t-body-sm flex items-center gap-sm text-muted"><Loader /> Đang mở đoạn gốc…</p>}
      {error && <p role="alert" className="notice-error t-body-sm">{error}</p>}
      {chunk && (
        <>
          <div className="flex flex-wrap items-center gap-sm">
            <span data-testid="badge-main" className={`pill-tag ${chunk.role === "MAIN" ? "badge-main" : "badge-secondary"}`}>
              {chunk.role === "MAIN" ? "CHÍNH" : "PHỤ"}
            </span>
            <strong className="t-body text-ink">{chunk.section} {chunk.sectionTitle}</strong>
            <span data-testid="chunk-location" className="pill-tag tag-neutral">
              {chunk.role === "MAIN" ? `tr. ${chunk.page}` : `slide ${chunk.page}`}
            </span>
          </div>
          <p className="t-body whitespace-pre-line text-text">{chunk.text}</p>
        </>
      )}
    </aside>
  );
}
