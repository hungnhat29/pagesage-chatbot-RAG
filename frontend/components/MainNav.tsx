"use client";
import Link from "next/link";
import { usePathname } from "next/navigation";

const LINKS = [
  { href: "/", label: "Thư viện môn học", match: (p: string) => p === "/" || p.startsWith("/courses") },
  { href: "/results", label: "Kết quả benchmark", match: (p: string) => p.startsWith("/results") },
];

/** Liên kết điều hướng chính; mục đang xem có aria-current="page" (S-19-4). */
export function MainNav() {
  const path = usePathname() ?? "/";
  return (
    <div className="flex flex-wrap items-center gap-lg">
      {LINKS.map((l) => (
        <Link key={l.href} href={l.href} className="nav-link" aria-current={l.match(path) ? "page" : undefined}>
          {l.label}
        </Link>
      ))}
    </div>
  );
}
