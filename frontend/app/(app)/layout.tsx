import Link from "next/link";
import { MainNav } from "@/components/MainNav";
import { AmbientShell } from "@/components/ambient/AmbientShell";
import { AmbientToggles } from "@/components/ambient/AmbientToggles";

/**
 * Khung các trang ứng dụng (thư viện, môn học, kết quả) — US-26: nền cầu mờ (1 canvas, aria-hidden) + thanh điều hướng
 * kính nổi có 2 công tắc. Landing `/` (app/(marketing)) có header riêng (US-23), không có nền này.
 */
export default function AppLayout({ children }: { children: React.ReactNode }) {
  return (
    <AmbientShell>
      <header className="g-nav glass mx-3 mt-4 max-w-content-max sm:mx-lg xl:mx-auto">
        <nav aria-label="Điều hướng chính" className="flex flex-wrap items-center gap-x-lg gap-y-1">
          <Link href="/" className="flex items-center gap-2.5 text-lg font-extrabold tracking-tight text-ink no-underline">
            <span aria-hidden="true" className="logo-tile" />
            Giấy Ôn Tập
          </Link>
          <MainNav />
          <AmbientToggles />
        </nav>
      </header>
      <main className="mx-3 flex max-w-content-max flex-col pt-7 pb-18 sm:mx-lg xl:mx-auto">{children}</main>
    </AmbientShell>
  );
}
