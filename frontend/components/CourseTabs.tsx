import Link from "next/link";

export type CourseTab = "doc" | "slides" | "alignment" | "discrepancy" | "qa" | "path";

const TABS: { key: CourseTab; label: string; href: (id: number) => string }[] = [
  { key: "doc", label: "Giáo trình", href: (id) => `/courses/${id}` },
  { key: "slides", label: "Tài liệu phụ", href: (id) => `/courses/${id}/slides` },
  { key: "alignment", label: "Đối chiếu", href: (id) => `/courses/${id}/alignment` },
  { key: "discrepancy", label: "Kiểm tra lệch", href: (id) => `/courses/${id}/discrepancy` },
  { key: "qa", label: "Hỏi đáp", href: (id) => `/courses/${id}/qa` },
  { key: "path", label: "Lộ trình ôn", href: (id) => `/courses/${id}/study-path` },
];

/** Pill bar chuyển giữa các phần của một môn (DESIGN.md v2: pill-bar / pill-active). */
export function CourseTabs({ courseId, current, badges, inner }: {
  courseId: number;
  current: CourseTab;
  badges?: Partial<Record<CourseTab, number>>;
  /** Nằm trong khối kính/tint của CourseHero: nền tô `glass-inner`, không blur (không lồng backdrop-filter, US-26). */
  inner?: boolean;
}) {
  return (
    <nav aria-label="Phần của môn học" className={`pill-bar rounded-xl sm:rounded-full${inner ? " glass-inner self-auto shadow-none" : ""}`}>
      {TABS.map((t) => (
        <Link key={t.key} href={t.href(courseId)} aria-current={current === t.key ? "page" : undefined} className="pill">
          {t.label}
          {(badges?.[t.key] ?? 0) > 0 && <span className="pill-tag tag-conflict px-2 py-1">{badges![t.key]}</span>}
        </Link>
      ))}
    </nav>
  );
}
