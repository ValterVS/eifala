import { mkdirSync } from "node:fs";
import { type Page, type TestInfo, expect } from "@playwright/test";

/** Test-only accounts seeded by the backend "e2e" profile (EndToEndSeed). */
export const ACCOUNTS = {
  agent: "atendente@e2e.eifala.test",
  multi: "multi@e2e.eifala.test",
  noWorkspace: "sem-empresa@e2e.eifala.test",
} as const;

/** Account locked by the rate-limit scenario: one per Playwright project, so each runs independently. */
export function rateLimitedAccount(testInfo: TestInfo): string {
  return `limite-${testInfo.project.name}@e2e.eifala.test`;
}

export function password(): string {
  const value = process.env.EIFALA_E2E_PASSWORD;
  if (!value) throw new Error("EIFALA_E2E_PASSWORD is not set (run through playwright.config.ts)");
  return value;
}

export async function login(page: Page, email: string, secret = password()) {
  await page.goto("/login");
  await page.getByLabel("E-mail").fill(email);
  await page.getByLabel("Senha", { exact: true }).fill(secret);
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
}

/** Screenshots go to web/e2e-screenshots (ignored by Git). */
export async function screenshot(page: Page, testInfo: TestInfo, name: string) {
  const directory = "e2e-screenshots";
  mkdirSync(directory, { recursive: true });
  await page.screenshot({ path: `${directory}/${testInfo.project.name}-${name}.png`, fullPage: true });
}

/** The form's own alert (Next.js also renders a hidden route announcer with role="alert"). */
export function formAlert(page: Page) {
  return page.locator("main").getByRole("alert");
}

export async function expectNoHorizontalScroll(page: Page) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow).toBeLessThanOrEqual(0);
}
