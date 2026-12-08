import type { Metadata } from "next";
import "@fontsource/be-vietnam-pro/400.css";
import "@fontsource/be-vietnam-pro/500.css";
import "@fontsource/be-vietnam-pro/600.css";
import "@fontsource/be-vietnam-pro/700.css";
import "@fontsource/be-vietnam-pro/800.css";
import "@fontsource/jetbrains-mono/400.css";
import "./globals.css";
import { PREFS_SCRIPT } from "@/lib/ambientPrefs";

export const metadata: Metadata = {
  title: "Giấy Ôn Tập — Trợ lý ôn tập",
  description: "Ôn thi từ giáo trình tiếng Anh, hỏi đáp tiếng Việt có trích dẫn trang sách.",
};

/**
 * Root layout duy nhất (US-26 R-26-2). Header + nền cầu mờ của trang ứng dụng ở app/(app)/layout.tsx;
 * landing `/` ở app/(marketing)/page.tsx tự có header (US-23). Script đặt html[data-surface] trước lần vẽ đầu (R-26-7).
 */
export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="vi" suppressHydrationWarning>
      <head>
        <script dangerouslySetInnerHTML={{ __html: PREFS_SCRIPT }} />
      </head>
      <body className="page-bg text-text">{children}</body>
    </html>
  );
}
