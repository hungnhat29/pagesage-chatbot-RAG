"use client";

import { useId, useState } from "react";
import { Loader } from "./Loader";

interface Props {
  onFile: (file: File) => void;
  busy: boolean;
}

/** Khay kéo-thả tải giáo trình (S-01-E, S-01-1, S-01-L). */
export function UploadTray({ onFile, busy }: Props) {
  const inputId = useId();
  const [dragging, setDragging] = useState(false);

  return (
    <div
      data-testid="upload-tray"
      data-dragging={dragging}
      className="upload-tray flex flex-col items-center gap-md"
      onDragOver={(e) => {
        e.preventDefault();
        setDragging(true);
      }}
      onDragLeave={() => setDragging(false)}
      onDrop={(e) => {
        e.preventDefault();
        setDragging(false);
        const f = e.dataTransfer.files?.[0];
        if (f && !busy) onFile(f);
      }}
    >
      <span aria-hidden="true" className="book-icon" />
      <p className="t-body-lg max-w-130 text-text">Môn này chưa có giáo trình. Kéo thả hoặc chọn tệp PDF (tối đa 100 MB).</p>
      {busy ? (
        <span className="btn btn-primary" aria-live="polite" aria-disabled="true">
          <Loader /> Đang xử lý…
        </span>
      ) : (
        <label htmlFor={inputId} className="btn btn-primary">
          Chọn tệp PDF
        </label>
      )}
      <input
        id={inputId}
        type="file"
        accept="application/pdf,.pdf"
        aria-label="Chọn tệp PDF"
        className="sr-only"
        disabled={busy}
        onChange={(e) => {
          const f = e.target.files?.[0];
          e.target.value = "";
          if (f) onFile(f);
        }}
      />
    </div>
  );
}
