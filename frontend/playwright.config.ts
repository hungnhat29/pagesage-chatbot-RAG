import { defineConfig, devices } from "@playwright/test";

/**
 * Hai project (skill e2e-from-spec):
 *  - mock: API giả lập bằng page.route, chạy với next dev ở máy dev / CI.
 *  - live: chỉ test gắn @live, chạy trên bản deploy (BASE_URL=http://<máy-demo>:3000).
 */
const live = process.env.BASE_URL;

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
    { name: "mock", grepInvert: /@live/, use: { ...devices["Desktop Chrome"] } },
    { name: "live", grep: /@live/, use: { ...devices["Desktop Chrome"] } },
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
