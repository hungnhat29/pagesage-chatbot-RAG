import type { Course } from "@/lib/types";
import { CourseHeader } from "./CourseHeader";
import { CourseTabs, type CourseTab } from "./CourseTabs";

/**
 * Đầu trang môn học (US-26): tên môn + thanh tab trong một khối. Mặc định là kính (`glass`, tầng 1);
 * trang Hỏi đáp dùng `tint` vì ô nhập câu hỏi đã là kính (tối đa 2 kính mỗi màn ngoài nav — bảng Áp dụng).
 */
export function CourseHero({ course, courseId, current, badges, variant = "glass" }: {
  course: Course;
  courseId: number;
  current: CourseTab;
  badges?: Partial<Record<CourseTab, number>>;
  variant?: "glass" | "tint";
}) {
  return (
    <section aria-label="Đầu trang môn học" className={`${variant} flex flex-wrap items-center justify-between gap-x-lg gap-y-md px-6.5 py-5.5`}>
      <CourseHeader course={course} />
      <CourseTabs courseId={courseId} current={current} badges={badges} inner />
    </section>
  );
}
