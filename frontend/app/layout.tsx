import type { Metadata } from "next";
import Link from "next/link";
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

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="vi">
      <body className="page-bg text-text">
        <header className="nav-bar sticky top-0 z-10">
          <nav
            className="mx-auto flex min-h-16 max-w-content-max flex-wrap items-center justify-between gap-md px-lg"
            aria-label="Điều hướng chính"
          >
            <Link href="/" className="flex items-center gap-2.5 text-lg font-extrabold tracking-tight text-ink no-underline">
              <span aria-hidden="true" className="logo-tile" />
              Giấy Ôn Tập
            </Link>
            <Link href="/" className="nav-link">Thư viện môn học</Link>
          </nav>
        </header>
        <main className="mx-auto flex max-w-content-max flex-col px-lg pt-9 pb-18">{children}</main>
      </body>
    </html>
  );
}
