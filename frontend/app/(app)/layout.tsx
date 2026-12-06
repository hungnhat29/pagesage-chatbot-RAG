import Link from "next/link";
import { MainNav } from "@/components/MainNav";

/** Khung các trang ứng dụng (thư viện, môn học, kết quả). Landing `/` có header riêng (US-23). */
export default function AppLayout({ children }: { children: React.ReactNode }) {
  return (
    <>
      <header className="nav-bar sticky top-0 z-10">
        <nav
          className="mx-auto flex min-h-16 max-w-content-max flex-wrap items-center justify-between gap-md px-lg"
          aria-label="Điều hướng chính"
        >
          <Link href="/" className="flex items-center gap-2.5 text-lg font-extrabold tracking-tight text-ink no-underline">
            <span aria-hidden="true" className="logo-tile" />
            Giấy Ôn Tập
          </Link>
          <MainNav />
        </nav>
      </header>
      <main className="mx-auto flex max-w-content-max flex-col px-lg pt-9 pb-18">{children}</main>
    </>
  );
}
