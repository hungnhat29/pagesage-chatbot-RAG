import type { Metadata } from "next";
import "@fontsource/be-vietnam-pro/400.css";
import "@fontsource/be-vietnam-pro/500.css";
import "@fontsource/be-vietnam-pro/600.css";
import "@fontsource/be-vietnam-pro/700.css";
import "@fontsource/be-vietnam-pro/800.css";
import "@fontsource/jetbrains-mono/400.css";
import "./globals.css";

export const metadata: Metadata = {
  title: "Giấy Ôn Tập — Trợ lý ôn tập",
  description: "Ôn thi từ giáo trình tiếng Anh, hỏi đáp tiếng Việt có trích dẫn trang sách.",
};

/** Header + khung trang ứng dụng nằm ở app/(app)/layout.tsx; landing `/` tự có header (US-23). */
export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="vi">
      <body className="page-bg text-text">{children}</body>
    </html>
  );
}
