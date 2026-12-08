/** US-26 S-26-11 — khung hàm tương phản (chưa làm). */
export type Rgb = [number, number, number];
export type TextKey = "ink" | "text" | "muted" | "accentText";
export type Surface = { name: string; base: string; alpha: number; saturate?: number; text: TextKey[] };

export const TEXT: Record<TextKey, string> = { ink: "", text: "", muted: "", accentText: "" };
export const AMB_GRADIENT: string[] = [];
export const SURFACES: Surface[] = [];

export function contrastRatio(_a: string, _b: string): number {
  throw new Error("chưa làm");
}
export function backdrops(): Rgb[] {
  throw new Error("chưa làm");
}
export function worstRatio(_s: Surface, _text: string): number {
  throw new Error("chưa làm");
}
