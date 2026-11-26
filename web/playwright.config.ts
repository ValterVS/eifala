import { randomBytes } from "node:crypto";
import { defineConfig } from "@playwright/test";

/**
 * End-to-end tests of the authentication flow through the real BFF and the real backend.
 *
 * Isolation: the backend runs with `spring-boot:test-run` (profile "e2e"), which starts a throwaway
 * PostgreSQL with Testcontainers and seeds test-only accounts. The development database is never touched.
 * The accounts' password is random per run and travels only through EIFALA_E2E_PASSWORD.
 *
 * Requirements: JDK 21 (JAVA_HOME), Docker running, a production build (`npm run test:e2e` builds first)
 * and Google Chrome (or set EIFALA_E2E_BROWSER_CHANNEL, e.g. "msedge"; or "chromium" after
 * `npx playwright install chromium`).
 */

const password = process.env.EIFALA_E2E_PASSWORD ?? `e2e-${randomBytes(18).toString("base64url")}`;
process.env.EIFALA_E2E_PASSWORD = password;

const BACKEND_PORT = 18080;
const WEB_PORT = 13000;
const WEB_WITHOUT_BACKEND_PORT = 13001;
const mavenWrapper = process.platform === "win32" ? String.raw`.\mvnw.cmd` : "./mvnw";

export default defineConfig({
  testDir: "./e2e",
  outputDir: "./test-results",
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 30_000,
  expect: { timeout: 10_000 },
  reporter: [["list"], ["html", { open: "never", outputFolder: "playwright-report" }]],
  use: {
    baseURL: `http://localhost:${WEB_PORT}`,
    channel: process.env.EIFALA_E2E_BROWSER_CHANNEL ?? "chrome",
    locale: "pt-BR",
    trace: "retain-on-failure",
  },
  projects: [
    { name: "desktop", use: { viewport: { width: 1440, height: 900 } } },
    { name: "mobile", use: { viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true, deviceScaleFactor: 3 } },
  ],
  webServer: [
    {
      command: `${mavenWrapper} -q -B spring-boot:test-run -Dspring-boot.run.profiles=e2e`,
      cwd: "../backend",
      url: `http://127.0.0.1:${BACKEND_PORT}/actuator/health`,
      env: { EIFALA_E2E_PASSWORD: password, EIFALA_E2E_BACKEND_PORT: String(BACKEND_PORT) },
      timeout: 300_000,
      reuseExistingServer: false,
      stdout: "ignore",
      stderr: "pipe",
    },
    {
      command: `npm run start -- -p ${WEB_PORT}`,
      url: `http://localhost:${WEB_PORT}/login`,
      env: { EIFALA_API_URL: `http://127.0.0.1:${BACKEND_PORT}` },
      timeout: 60_000,
      reuseExistingServer: false,
    },
    {
      // Same build pointed at an address where nothing listens: the "backend unavailable" scenario.
      command: `npm run start -- -p ${WEB_WITHOUT_BACKEND_PORT}`,
      url: `http://localhost:${WEB_WITHOUT_BACKEND_PORT}/login`,
      env: { EIFALA_API_URL: "http://127.0.0.1:1" },
      timeout: 60_000,
      reuseExistingServer: false,
    },
  ],
});
