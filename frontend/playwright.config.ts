import { defineConfig, devices } from "@playwright/test";

/**
 * Hai project (skill e2e-from-spec):
 *  - mock: API giả lập bằng page.route, chạy với next dev ở máy dev / CI.
 *  - live: chỉ test gắn @live, chạy trên bản deploy (BASE_URL=http://<máy-demo>:3000).
 */
const live = process.env.BASE_URL;

/** WebGL trong Chromium headless (cảnh 3D landing, US-23): ANGLE trên SwiftShader. */
const WEBGL = { args: ["--use-angle=swiftshader", "--enable-unsafe-swiftshader"] };

export default defineConfig({
  testDir: "./e2e",
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 30_000,
  reporter: [["list"], ["html", { open: "never" }]],
  use: {
    baseURL: live ?? "http://localhost:3100",
    // Bản deploy sau Caddy Basic Auth: LIVE_USER / LIVE_PASS
    httpCredentials: process.env.LIVE_USER
      ? { username: process.env.LIVE_USER, password: process.env.LIVE_PASS ?? "" }
      : undefined,
    reducedMotion: "reduce",
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
  },
  projects: [
    { name: "mock", grepInvert: /@live/, use: { ...devices["Desktop Chrome"], launchOptions: WEBGL } },
    { name: "live", grep: /@live/, use: { ...devices["Desktop Chrome"], launchOptions: WEBGL } },
    // US-23 S-23-8: sinh ảnh chuẩn từ design/handoff/landing-3d/preview (chạy tay, không nằm trong make e2e)
    { name: "landing-baseline", testMatch: /landing3d\.baseline\.ts/, use: { ...devices["Desktop Chrome"], launchOptions: WEBGL } },
    // US-26 S-26-12: ảnh preview glass-ui + ảnh app trước/sau (chạy tay, SHOT_TAG=before|after)
    { name: "glass-baseline", testMatch: /glass\.baseline\.ts/, use: { ...devices["Desktop Chrome"], launchOptions: WEBGL } },
  ],
  webServer: live
    ? undefined
    : {
        command: "npm run build && npx next start -p 3100",
        url: "http://localhost:3100",
        reuseExistingServer: !process.env.CI,
        timeout: 300_000,
        env: { BACKEND_URL: "http://127.0.0.1:9" },
      },
});
