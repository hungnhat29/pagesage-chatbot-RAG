import type { Page, Route } from "@playwright/test";
import fs from "node:fs";
import path from "node:path";

/** Đọc fixture JSON trong e2e/fixtures/api (hợp đồng theo specs/US-01, US-11 plan.md). */
export function fixture<T = unknown>(name: string): T {
  const file = path.join(__dirname, "..", "fixtures", "api", `${name}.json`);
  return JSON.parse(fs.readFileSync(file, "utf-8")) as T;
}

export function error(code: string, message: string) {
  return { code, message };
}

type Handler = (route: Route) => Promise<void> | void;

/**
 * Chặn mọi request /api/** và trả theo bảng "METHOD /đường-dẫn" → handler.
 * Request không có trong bảng → 599 để test lộ ra ngay (không rơi xuống backend thật).
 */
export async function mockApi(page: Page, table: Record<string, Handler>) {
  await page.route("**/api/**", async (route) => {
    const req = route.request();
    const url = new URL(req.url());
    const key = `${req.method()} ${url.pathname}`;
    const handler = table[key];
    if (!handler) {
      await route.fulfill({ status: 599, json: error("UNMOCKED", key) });
      return;
    }
    await handler(route);
  });
}

export const json = (body: unknown, status = 200): Handler => (route) => route.fulfill({ status, json: body });

/** Trì hoãn phản hồi để thấy trạng thái đang tải; trả hàm nhả phản hồi. */
export function deferred(body: unknown, status = 200) {
  let release!: () => void;
  const gate = new Promise<void>((r) => (release = r));
  const handler: Handler = async (route) => {
    await gate;
    await route.fulfill({ status, json: body });
  };
  return { handler, release };
}
