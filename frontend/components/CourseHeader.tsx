import Link from "next/link";
import type { Course } from "@/lib/types";

/** Đầu trang môn học: quay lại thư viện, tên môn, nguồn CHÍNH (DESIGN.md v2, artboard Course-Textbook). */
export function CourseHeader({ course }: { course: Course }) {
  return (
    <div className="flex flex-col gap-1.5">
      <Link href="/courses" className="back-link">← Thư viện môn học</Link>
      <h1 className="t-display">{course.name}</h1>
      <span className="flex flex-wrap items-center gap-sm t-body-sm">
        <span className="pill-tag badge-main">CHÍNH</span>
        <span>{course.mainDocument ? course.mainDocument.filename : "Chưa có giáo trình"}</span>
        {(course.secondaryDocuments?.length ?? 0) > 0 && (
          <>
            <span className="pill-tag badge-secondary">PHỤ</span>
            <span>{course.secondaryDocuments!.length} bộ slide</span>
          </>
        )}
      </span>
    </div>
  );
}
