"use client";
import type { Citation } from "@/lib/types";

/** Chip trích dẫn dạng [6.1, tr. 226], bấm mở đoạn gốc (S-11-4). */
export function CitationChip({ citation, onOpen }: { citation: Citation; onOpen: (chunkId: number) => void }) {
  return (
    <button type="button" data-testid="citation-chip" className="chip-citation" onClick={() => onOpen(citation.chunkId)}>
      {citation.label}
    </button>
  );
}
