/** US-14: gộp số slide thành khoảng ("4–5, 12, 17"). */
export function slideRanges(slides: number[]): string {
  const sorted = [...slides].sort((a, b) => a - b);
  const parts: string[] = [];
  for (let i = 0; i < sorted.length; i++) {
    const start = sorted[i];
    while (i + 1 < sorted.length && sorted[i + 1] === sorted[i] + 1) i++;
    parts.push(sorted[i] === start ? `${start}` : `${start}–${sorted[i]}`);
  }
  return parts.join(", ");
}

/** US-14: khoảng trang in ("tr. 226" hoặc "tr. 227–229"). */
export function pageRange(start: number, end: number): string {
  return end > start ? `tr. ${start}–${end}` : `tr. ${start}`;
}
