import Link from "next/link";

export type CourseTab = "doc" | "slides" | "qa";

const TABS: { key: CourseTab; label: string; href: (id: number) => string }[] = [
  { key: "doc", label: "Giáo trình", href: (id) => `/courses/${id}` },
  { key: "slides", label: "Tài liệu phụ", href: (id) => `/courses/${id}/slides` },
  { key: "qa", label: "Hỏi đáp", href: (id) => `/courses/${id}/qa` },
];

/** Pill bar chuyển giữa các phần của một môn (DESIGN.md v2: pill-bar / pill-active). */
export function CourseTabs({ courseId, current }: { courseId: number; current: CourseTab }) {
  return (
    <nav aria-label="Phần của môn học" className="pill-bar">
      {TABS.map((t) => (
        <Link key={t.key} href={t.href(courseId)} aria-current={current === t.key ? "page" : undefined} className="pill">
          {t.label}
        </Link>
      ))}
    </nav>
  );
}
