"use client";
import type { TocSection } from "@/lib/types";

interface Props {
  sections: TocSection[];
  selectedId: number | null;
  onSelect: (section: TocSection) => void;
  /** S-24-31: tài liệu chưa READY → đánh dấu mục còn chờ chỉ mục. */
  showIndexState?: boolean;
}

/** Cây mục lục tối đa 3 cấp, mỗi mục có số trang in (S-01-11). */
export function TocTree({ sections, selectedId, onSelect, showIndexState = false }: Props) {
  return (
    <nav aria-label="Mục lục" data-testid="toc-tree">
      <ul className="flex flex-col gap-0.5">
        {sections.map((s) => (
          <TocNode key={s.id} section={s} selectedId={selectedId} onSelect={onSelect} showIndexState={showIndexState} />
        ))}
      </ul>
    </nav>
  );
}

const indent: Record<number, string> = { 1: "pl-3", 2: "pl-7", 3: "pl-11" };

function TocNode({ section, selectedId, onSelect, showIndexState }: { section: TocSection } & Omit<Props, "sections">) {
  const selected = selectedId === section.id;
  const state = showIndexState ? section.indexState : undefined;
  const pending = state === "PENDING" || state === "PARTIAL";
  return (
    <li>
      {/* toc-item chỉ bọc chính mục này (không gồm mục con) để mỗi mục có đúng một số trang */}
      <div data-testid="toc-item" data-level={section.level} data-number={section.number ?? undefined}
           data-index-state={state}>
        <button
          type="button"
          aria-current={selected ? "true" : undefined}
          onClick={() => onSelect(section)}
          className={`toc-item t-body-sm ${indent[section.level] ?? "pl-11"} ${section.level === 1 ? "font-semibold text-ink" : ""}`}
        >
          <span>{section.title}</span>
          <span className="flex shrink-0 flex-col items-end">
            <span data-testid="toc-page" className="whitespace-nowrap text-xs text-muted">
              tr. {section.printedPage}
            </span>
            {pending && <span data-testid="toc-index-pending" className="whitespace-nowrap text-xs text-muted">chờ chỉ mục</span>}
          </span>
        </button>
      </div>
      {section.children.length > 0 && (
        <ul className="flex flex-col gap-0.5">
          {section.children.map((c) => (
            <TocNode key={c.id} section={c} selectedId={selectedId} onSelect={onSelect} showIndexState={showIndexState} />
          ))}
        </ul>
      )}
    </li>
  );
}
