"use client";
import Link from "next/link";
import { usePathname } from "next/navigation";

const LINKS = [
  { href: "/courses", label: "Thư viện môn học", match: (p: string) => p.startsWith("/courses") },
  { href: "/results", label: "Kết quả benchmark", match: (p: string) => p.startsWith("/results") },
];

/** Liên kết điều hướng chính; mục đang xem có aria-current="page" (S-19-4), dạng pill nền ink trên kính (US-26). */
export function MainNav() {
  const path = usePathname() ?? "/";
  return (
    <div className="flex flex-wrap items-center gap-1 md:ml-auto">
      {LINKS.map((l) => (
        <Link key={l.href} href={l.href} className="nav-link" aria-current={l.match(path) ? "page" : undefined}>
          {l.label}
        </Link>
      ))}
    </div>
  );
}
