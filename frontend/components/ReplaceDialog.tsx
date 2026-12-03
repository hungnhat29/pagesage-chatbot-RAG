"use client";
import { useEffect, useRef } from "react";

/** Hộp thoại hỏi thay giáo trình CHÍNH (S-01-6). */
export function ReplaceDialog({ message, onReplace, onKeep }: { message: string; onReplace: () => void; onKeep: () => void }) {
  const keepRef = useRef<HTMLButtonElement>(null);
  useEffect(() => keepRef.current?.focus(), []);
  return (
    <div className="scrim fixed inset-0 z-30 flex items-center justify-center p-md">
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="replace-title"
        data-testid="replace-dialog"
        className="card flex max-w-120 flex-col gap-md"
        onKeyDown={(e) => e.key === "Escape" && onKeep()}
      >
        <h2 id="replace-title" className="t-h3">Thay giáo trình CHÍNH?</h2>
        <p className="t-body">{message}</p>
        <div className="flex flex-wrap justify-end gap-sm">
          <button ref={keepRef} type="button" className="btn btn-secondary" onClick={onKeep}>Giữ giáo trình cũ</button>
          <button type="button" className="btn btn-primary" onClick={onReplace}>Thay thế</button>
        </div>
      </div>
    </div>
  );
}
