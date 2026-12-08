"use client";
import dynamic from "next/dynamic";

/**
 * Trang giới thiệu 3D kể chuyện theo cuộn (US-23, thay US-22 R-22-6).
 * Cảnh R3F chỉ chạy ở trình duyệt (ssr: false); khi chunk chưa về hiện khung chờ nền sky (S-23-L).
 */
const StoryLanding = dynamic(() => import("@/components/landing3d/story/StoryLanding").then((m) => m.StoryLanding), {
  ssr: false,
  loading: () => (
    <div data-testid="landing-loading" aria-busy="true" aria-label="Đang tải trang giới thiệu" className="min-h-svh bg-sky" />
  ),
});

export default function LandingPage() {
  return <StoryLanding fontUrl="/fonts/BeVietnamPro_600SemiBold.ttf" libraryHref="/courses" />;
}
