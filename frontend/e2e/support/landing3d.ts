import fs from "node:fs";
import path from "node:path";
import { expect, type Page } from "@playwright/test";

/** US-23: helper dùng chung cho e2e landing 3D và cho việc sinh ảnh chuẩn từ preview (S-23-8). */

export const SIZES = [
  { w: 1440, h: 900 },
  { w: 2200, h: 1200 },
  { w: 390, h: 844 },
] as const;
export const STEP_COUNT = 6;
export const HEADER = 64;
export const PREVIEW = path.resolve(__dirname, "..", "..", "..", "design", "handoff", "landing-3d", "preview", "index.html");

export const shotName = (w: number, h: number, step: number) => `landing-${w}x${h}-${step}.png`;

/**
 * Preview tải font trang từ Google Fonts; app dùng @fontsource. Để hai bên cùng font (S-23-8),
 * trả CSS @fontsource cục bộ cho mọi request fonts.googleapis.com.
 */
export async function routeGoogleFonts(page: Page) {
  const root = path.resolve(__dirname, "..", "..", "node_modules", "@fontsource");
  const files: [string, string][] = [
    ["be-vietnam-pro", "400"], ["be-vietnam-pro", "500"], ["be-vietnam-pro", "600"], ["be-vietnam-pro", "700"],
    ["be-vietnam-pro", "800"], ["jetbrains-mono", "400"], // đúng các weight app nạp trong app/layout.tsx
  ];
  const css = files
    .filter(([fam, w]) => fs.existsSync(path.join(root, fam, `${w}.css`)))
    .map(([fam, w]) => fs.readFileSync(path.join(root, fam, `${w}.css`), "utf8")
      .replace(/url\(\.\/files\/([^)]+)\)/g, (_m, f) => `url(https://fontsource.local/${fam}/files/${f})`))
    .join("\n");
  await page.route("https://fonts.googleapis.com/**", (r) => r.fulfill({ contentType: "text/css", body: css }));
  await page.route("https://fonts.gstatic.com/**", (r) => r.abort());
  await page.route("https://fontsource.local/**", (r) => {
    const rel = new URL(r.request().url()).pathname.slice(1);
    r.fulfill({ path: path.join(root, rel), contentType: "font/woff2" });
  });
}

/** Chờ WebGL tạo xong (sân khấu có lớp is-ready). */
export async function waitStageReady(page: Page) {
  await expect(page.locator(".gt-stage.is-ready")).toHaveCount(1, { timeout: 30_000 });
}

/** Tới bước i giống nút timeline (scrollIntoView giữa màn); bước 0 về đầu trang. */
export async function gotoStep(page: Page, i: number) {
  await page.evaluate((i) => {
    if (i === 0) window.scrollTo({ top: 0, behavior: "instant" });
    else document.getElementById("buoc-" + i)!.scrollIntoView({ block: "center", behavior: "instant" });
  }, i);
  await frames(page, 2);
}

/** Cuộn để mốc giữa màn nằm ở vị trí f trong quãng tâm bước i → tâm bước i+1 (cách StoryLanding.update tính p). */
export async function scrollToF(page: Page, i: number, f: number) {
  await page.evaluate(([i, f]) => {
    const mid = (k: number) => { const r = document.getElementById("buoc-" + k)!.getBoundingClientRect(); return r.top + window.scrollY + r.height / 2; };
    const a = mid(i), b = mid(i + 1);
    window.scrollTo({ top: a + f * (b - a) - window.innerHeight / 2, behavior: "instant" });
  }, [i, f] as const);
  await frames(page, 2);
}

/**
 * "Ảnh canvas" (S-23-2/3/6): chỉ hình WebGL. Thẻ chữ (.gt-steps) cuộn theo trang và HUD (.gt-hud-wrap, thanh fill theo p)
 * nằm đè lên vùng canvas, nên ẩn chúng khi chụp — nếu không, ảnh đổi theo vị trí cuộn dù camera đứng yên.
 */
export const CANVAS_ONLY = ".gt-steps, .gt-hud-wrap { visibility: hidden !important; }";
export const canvasShot = (page: Page) => page.locator("canvas").first().screenshot({ style: CANVAS_ONLY });

export async function frames(page: Page, n: number) {
  await page.evaluate((n) => new Promise<void>((res) => {
    let k = 0; const tick = () => (++k >= n ? res() : requestAnimationFrame(tick)); requestAnimationFrame(tick);
  }), n);
}

/**
 * Ảnh canvas khi cảnh đã đứng yên (frameloop demand: ngừng vẽ khi camera tới đích): 2 lần chụp liền nhau giống nhau.
 * Giảm chấn chặn dt ≤ 0,05 nên số khung để hội tụ cố định (~30); swiftshader vẽ ~150 ms/khung → đo được ~15 s.
 */
export async function stableCanvas(page: Page, timeoutMs = 45_000) {
  const end = Date.now() + timeoutMs;
  let prev = await canvasShot(page);
  while (Date.now() < end) {
    await frames(page, 3);
    const cur = await canvasShot(page);
    if (cur.equals(prev)) return cur;
    prev = cur;
  }
  throw new Error("canvas không đứng yên sau " + timeoutMs + " ms");
}

/** Ảnh toàn khung khi đã đứng yên — dùng cho ảnh chuẩn (cùng tùy chọn với toHaveScreenshot). */
export async function stableViewport(page: Page, timeoutMs = 15_000) {
  const opts = { animations: "disabled", caret: "hide", scale: "css" } as const;
  const end = Date.now() + timeoutMs;
  let prev = await page.screenshot(opts);
  while (Date.now() < end) {
    await frames(page, 3);
    const cur = await page.screenshot(opts);
    if (cur.equals(prev)) return cur;
    prev = cur;
  }
  throw new Error("trang không đứng yên sau " + timeoutMs + " ms");
}

/** Số màu khác nhau trong ảnh PNG (giải mã trong trình duyệt) — phân biệt cảnh có hình với khung trống một màu. */
export async function distinctColors(page: Page, png: Buffer) {
  return page.evaluate(async (b64) => {
    const img = new Image(); img.src = "data:image/png;base64," + b64; await img.decode();
    const c = document.createElement("canvas"); c.width = img.width; c.height = img.height;
    const ctx = c.getContext("2d")!; ctx.drawImage(img, 0, 0);
    const d = ctx.getImageData(0, 0, c.width, c.height).data; const set = new Set<number>();
    for (let i = 0; i < d.length; i += 4 * 97) set.add((d[i] << 16) | (d[i + 1] << 8) | d[i + 2]);
    return set.size;
  }, png.toString("base64"));
}

/**
 * Tỉ lệ điểm ảnh lệch giữa 2 PNG cùng cỡ, theo cách so của pixelmatch (Playwright toHaveScreenshot):
 * lệch khi sai khác YIQ > threshold (mặc định 0,2). Không bỏ qua điểm khử răng cưa (chặt hơn Playwright).
 */
export async function diffRatio(page: Page, a: Buffer, b: Buffer, threshold = 0.2) {
  return page.evaluate(async ([a64, b64, t]) => {
    const px = async (b64: string) => {
      const img = new Image(); img.src = "data:image/png;base64," + b64; await img.decode();
      const c = document.createElement("canvas"); c.width = img.width; c.height = img.height;
      const ctx = c.getContext("2d")!; ctx.drawImage(img, 0, 0);
      return ctx.getImageData(0, 0, c.width, c.height);
    };
    const [A, B] = [await px(a64 as string), await px(b64 as string)];
    if (A.width !== B.width || A.height !== B.height) return 1;
    const max = 35215 * (t as number) * (t as number);
    let n = 0;
    for (let i = 0; i < A.data.length; i += 4) {
      const dr = A.data[i] - B.data[i], dg = A.data[i + 1] - B.data[i + 1], db = A.data[i + 2] - B.data[i + 2];
      const y = dr * 0.29889531 + dg * 0.58662247 + db * 0.11448223;
      const ii = dr * 0.59597799 - dg * 0.2741761 - db * 0.32180189;
      const q = dr * 0.21147017 - dg * 0.52261711 + db * 0.31114694;
      if (0.5053 * y * y + 0.299 * ii * ii + 0.1957 * q * q > max) n++;
    }
    return n / (A.width * A.height);
  }, [a.toString("base64"), b.toString("base64"), threshold] as const);
}

/** "Giống nhau" theo tiêu chí S-23-8 (≤ 1% điểm ảnh lệch) — dùng cho S-23-2/3 (spec v3). */
export const same = async (page: Page, a: Buffer, b: Buffer) => (await diffRatio(page, a, b)) <= 0.01;

/** Init script: làm trình duyệt không tạo được WebGL (S-23-X1). */
export function disableWebGL() {
  const orig = HTMLCanvasElement.prototype.getContext;
  // @ts-expect-error ghi đè để giả lập máy không có WebGL
  HTMLCanvasElement.prototype.getContext = function (type: string, ...a: unknown[]) {
    return /webgl/.test(type) ? null : (orig as (...x: unknown[]) => unknown).call(this, type, ...a);
  };
}

/** Init script: đếm Worker được tạo (S-23-7: troika useWorker:false). */
export function countWorkers() {
  const W = window.Worker;
  (window as unknown as { __workers: number }).__workers = 0;
  window.Worker = class extends W {
    constructor(...a: ConstructorParameters<typeof Worker>) { super(...a); (window as unknown as { __workers: number }).__workers++; }
  };
}
