import { mkdirSync } from "node:fs";
import AxeBuilder from "@axe-core/playwright";
import { type Locator, type Page, type TestInfo, expect } from "@playwright/test";

/** Test-only accounts seeded by the backend "e2e" profile (EndToEndSeed). */
export const ACCOUNTS = {
  agent: "atendente@e2e.eifala.test",
  multi: "multi@e2e.eifala.test",
  noWorkspace: "sem-empresa@e2e.eifala.test",
  longNames: "nome-longo-para-verificar-quebra-de-texto@e2e.eifala.test",
} as const;

/** Session cookie of the production build (the e2e backend keeps the production defaults). */
export const SESSION_COOKIE = "__Host-eifala_session";

/** Account locked by the rate-limit scenario: one per Playwright project, so each runs independently. */
export function rateLimitedAccount(testInfo: TestInfo): string {
  return `limite-${testInfo.project.name}@e2e.eifala.test`;
}

export function password(): string {
  const value = process.env.EIFALA_E2E_PASSWORD;
  if (!value) throw new Error("EIFALA_E2E_PASSWORD is not set (run through playwright.config.ts)");
  return value;
}

export const WORKSPACE_URL = /\/app\/[0-9a-f-]{36}$/;

export async function login(page: Page, email: string, secret = password()) {
  await page.goto("/login");
  await page.getByLabel("E-mail").fill(email);
  await page.getByLabel("Senha", { exact: true }).fill(secret);
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
}

/** Logs in and waits for the page the user lands on. */
export async function loginAndLand(page: Page, email: string, landing: RegExp = WORKSPACE_URL) {
  await login(page, email);
  await expect(page).toHaveURL(landing);
}

/** Logs in a multi-workspace user and opens one of their workspaces from the selection page. */
export async function openWorkspace(page: Page, email: string, workspaceName: string) {
  await loginAndLand(page, email, /\/select-workspace$/);
  await page.getByRole("button", { name: `Entrar em ${workspaceName}` }).click();
  await expect(page).toHaveURL(WORKSPACE_URL);
  await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
}

export function workspaceIdFrom(page: Page): string {
  const match = new URL(page.url()).pathname.match(/^\/app\/([0-9a-f-]{36})$/);
  if (!match) throw new Error(`not a workspace page: ${page.url()}`);
  return match[1];
}

/**
 * Screenshots of this stage go to web/e2e-screenshots/stage-4 (ignored by Git). The name is prefixed with
 * the project (desktop or mobile) unless a full name is given.
 */
export async function screenshot(page: Page, testInfo: TestInfo, name: string, options: { fullName?: boolean; fullPage?: boolean } = {}) {
  const directory = "e2e-screenshots/stage-4";
  mkdirSync(directory, { recursive: true });
  const file = options.fullName ? name : `${testInfo.project.name}-${name}`;
  await page.screenshot({ path: `${directory}/${file}.png`, fullPage: options.fullPage ?? false });
}

/** The page's own alerts (Next.js also renders a hidden route announcer with role="alert"). */
export function formAlert(page: Page) {
  return page.locator("main").getByRole("alert");
}

export async function expectNoHorizontalScroll(page: Page) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow).toBeLessThanOrEqual(0);
}

/** The element is entirely inside the viewport (menus must never open off-screen). */
export async function expectInsideViewport(page: Page, locator: Locator) {
  const box = await locator.boundingBox();
  const viewport = page.viewportSize();
  expect(box).not.toBeNull();
  expect(viewport).not.toBeNull();
  expect(box!.x).toBeGreaterThanOrEqual(0);
  expect(box!.y).toBeGreaterThanOrEqual(0);
  expect(box!.x + box!.width).toBeLessThanOrEqual(viewport!.width);
  expect(box!.y + box!.height).toBeLessThanOrEqual(viewport!.height);
}

/**
 * Records Content Security Policy violations reported by the browser. Call before navigating; read
 * with cspViolations().
 */
export async function trackCspViolations(page: Page) {
  await page.addInitScript(() => {
    const store: string[] = [];
    Object.defineProperty(window, "__cspViolations", { value: store });
    document.addEventListener("securitypolicyviolation", (event) => {
      store.push(`${event.violatedDirective} ${event.blockedURI} ${event.sourceFile}:${event.lineNumber}`);
    });
  });
}

export async function cspViolations(page: Page): Promise<string[]> {
  return page.evaluate(() => (window as unknown as { __cspViolations?: string[] }).__cspViolations ?? []);
}

/**
 * Automated accessibility check with axe-core against WCAG 2.0, 2.1 and 2.2 levels A and AA. Rules are
 * never disabled to hide real problems. An automated pass is not a statement of full conformance.
 */
export async function expectNoAccessibilityViolations(page: Page, context?: string) {
  const results = await new AxeBuilder({ page })
    .withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa", "wcag22aa", "best-practice"])
    .analyze();
  const summary = results.violations.map(
    (violation) => `${violation.id} (${violation.impact}): ${violation.nodes.map((node) => node.target.join(" ")).join(", ")}`,
  );
  expect(summary, `axe violations${context ? ` on ${context}` : ""}`).toEqual([]);
}

/** Below the lg breakpoint (1024 px) the sidebar lives in the navigation drawer. */
export function usesDrawer(page: Page): boolean {
  return (page.viewportSize()?.width ?? 0) < 1024;
}

export async function openNavigationIfNeeded(page: Page) {
  if (usesDrawer(page)) {
    await page.getByRole("button", { name: "Abrir menu de navegação" }).click();
    await expect(page.getByRole("dialog", { name: "Menu de navegação" })).toBeVisible();
  }
}

export async function openAccountMenu(page: Page) {
  await openNavigationIfNeeded(page);
  await page.getByRole("button", { name: /Menu da conta/ }).click();
  await expect(page.getByRole("group", { name: "Conta" })).toBeVisible();
}
