import { ORBS } from "@/components/ambient/AmbientBackground";

/**
 * US-26 R-26-11 — tương phản chữ trên 3 tầng bề mặt kính (DESIGN.md v2.1), tính trên nền xấu nhất.
 * Màu nền hiệu dụng = α·base + (1−α)·C, C chạy qua mọi màu quả cầu (cả bản tối 0,92× — hệ số sáng nhỏ nhất của
 * shader) và gradient .amb-root. Blur chỉ lấy trung bình nên không vượt ra ngoài các màu cực trị này.
 */
export type Rgb = [number, number, number];
export type TextKey = "ink" | "text" | "muted" | "accentText";
export type Surface = { name: string; base: string; alpha: number; saturate?: number; text: TextKey[] };

export const TEXT: Record<TextKey, string> = { ink: "#231B16", text: "#3B2F27", muted: "#6E5F53", accentText: "#8E3B1F" };

/** Màu gradient CSS của .amb-root (glass.css). */
export const AMB_GRADIENT = ["#FBF1CF", "#BFE3C6", "#EEF4DF", "#CFE8D2"];

const ALL: TextKey[] = ["ink", "text", "muted", "accentText"];
/** α nhỏ nhất của mỗi tầng trong glass.css. Kính có backdrop saturate(1.4) → tính cả hai trường hợp. */
export const SURFACES: Surface[] = [
  { name: "glass", base: "#FFFFFF", alpha: 0.2, saturate: 1.4, text: ["ink", "text"] },
  { name: "tint", base: "#FFFDF6", alpha: 0.85, text: ALL },
  { name: "surface", base: "#FFFDF6", alpha: 0.86, text: ALL },
  { name: "surface-solid", base: "#FFFDF6", alpha: 0.96, text: ALL },
];

/** Độ tối nhỏ nhất shader nhân vào màu quả cầu (col *= 0.92 + 0.14·diff). */
const SHADE_MIN = 0.92;

export const hexToRgb = (h: string): Rgb => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16) / 255) as Rgb;

const linear = (c: number) => (c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
const luminance = ([r, g, b]: Rgb) => 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b);

function ratio(a: Rgb, b: Rgb) {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}

export const contrastRatio = (a: string, b: string) => ratio(hexToRgb(a), hexToRgb(b));

const over = (top: Rgb, alpha: number, bottom: Rgb): Rgb => top.map((t, i) => alpha * t + (1 - alpha) * bottom[i]) as Rgb;

/** Ma trận saturate() của Filter Effects, kẹp [0, 1]. */
function saturate([r, g, b]: Rgb, s: number): Rgb {
  const m = [
    [0.213 + 0.787 * s, 0.715 - 0.715 * s, 0.072 - 0.072 * s],
    [0.213 - 0.213 * s, 0.715 + 0.285 * s, 0.072 - 0.072 * s],
    [0.213 - 0.213 * s, 0.715 - 0.715 * s, 0.072 + 0.928 * s],
  ];
  return m.map((row) => Math.min(1, Math.max(0, row[0] * r + row[1] * g + row[2] * b))) as Rgb;
}

/** Mọi màu có thể nằm dưới một bề mặt: màu quả cầu, bản tối của chúng, gradient nền. */
export function backdrops(): Rgb[] {
  const orb = [...new Set(ORBS.flatMap((o) => [o.a, o.b]))].map(hexToRgb);
  return [...orb, ...orb.map((c) => c.map((v) => v * SHADE_MIN) as Rgb), ...AMB_GRADIENT.map(hexToRgb)];
}

/** Tỉ lệ tương phản nhỏ nhất của chữ `text` trên bề mặt `s` qua mọi nền có thể. */
export function worstRatio(s: Surface, text: string): number {
  const fg = hexToRgb(text);
  const base = hexToRgb(s.base);
  return Math.min(...backdrops().flatMap((c) => {
    const under = s.saturate ? [c, saturate(c, s.saturate)] : [c];
    return under.map((u) => ratio(fg, over(base, s.alpha, u)));
  }));
}
