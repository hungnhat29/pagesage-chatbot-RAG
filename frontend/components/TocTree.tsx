"use client";
import type { TocSection } from "@/lib/types";

interface Props {
  sections: TocSection[];
  selectedId: number | null;
  onSelect: (section: TocSection) => void;
}

/** Cây mục lục tối đa 3 cấp, mỗi mục có số trang in (S-01-11). */
export function TocTree({ sections, selectedId, onSelect }: Props) {
  return (
    <nav aria-label="Mục lục" data-testid="toc-tree">
      <ul className="flex flex-col gap-0.5">
        {sections.map((s) => (
          <TocNode key={s.id} section={s} selectedId={selectedId} onSelect={onSelect} />
        ))}
      </ul>
    </nav>
  );
}

const indent: Record<number, string> = { 1: "pl-3", 2: "pl-7", 3: "pl-11" };

function TocNode({ section, selectedId, onSelect }: { section: TocSection } & Omit<Props, "sections">) {
  const selected = selectedId === section.id;
  return (
    <li>
      {/* toc-item chỉ bọc chính mục này (không gồm mục con) để mỗi mục có đúng một số trang */}
      <div data-testid="toc-item" data-level={section.level} data-number={section.number ?? undefined}>
        <button
          type="button"
          aria-current={selected ? "true" : undefined}
          onClick={() => onSelect(section)}
          className={`toc-item t-body-sm ${indent[section.level] ?? "pl-11"} ${section.level === 1 ? "font-semibold text-ink" : ""}`}
        >
          <span>{section.title}</span>
          <span data-testid="toc-page" className="shrink-0 whitespace-nowrap text-xs text-muted">
            tr. {section.printedPage}
          </span>
        </button>
      </div>
      {section.children.length > 0 && (
        <ul className="flex flex-col gap-0.5">
          {section.children.map((c) => (
            <TocNode key={c.id} section={c} selectedId={selectedId} onSelect={onSelect} />
          ))}
        </ul>
      )}
    </li>
  );
}
