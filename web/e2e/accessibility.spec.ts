import { expect, test } from "@playwright/test";
import {
  ACCOUNTS,
  expectNoAccessibilityViolations,
  login,
  loginAndLand,
  openAccountMenu,
  openNavigationIfNeeded,
  openWorkspace,
  usesDrawer,
} from "./support";

/**
 * Automated WCAG 2.2 A/AA checks with axe-core on every screen and open state of this stage. They catch
 * a subset of problems only (contrast, names, roles, landmarks, structure); keyboard, focus and screen
 * reader behavior are covered by the other specs and by manual review (docs/design-system.md).
 */
test.describe("accessibility (axe-core)", () => {
  test("login, including the error state", async ({ page }) => {
    await page.goto("/login");
    await expectNoAccessibilityViolations(page, "login");

    await login(page, ACCOUNTS.agent, "senha-incorreta-123");
    await expect(page.locator("main").getByRole("alert")).toBeVisible();
    await expectNoAccessibilityViolations(page, "login with error");
  });

  test("workspace selection and its empty state", async ({ page, browser }) => {
    await loginAndLand(page, ACCOUNTS.multi, /\/select-workspace$/);
    await expectNoAccessibilityViolations(page, "select workspace");

    const other = await browser.newContext();
    const empty = await other.newPage();
    await loginAndLand(empty, ACCOUNTS.noWorkspace, /\/select-workspace$/);
    await expectNoAccessibilityViolations(empty, "no workspace");
    await other.close();
  });

  test("overview with the account menu and workspace switcher open", async ({ page }) => {
    await openWorkspace(page, ACCOUNTS.multi, "Clínica Aurora");
    await expectNoAccessibilityViolations(page, "overview");

    await openAccountMenu(page);
    await expectNoAccessibilityViolations(page, "account menu");
    await page.keyboard.press("Escape");

    await page.getByRole("button", { name: /Trocar de empresa/ }).click();
    await expect(page.getByRole("group", { name: "Trocar de empresa" })).toBeVisible();
    await expectNoAccessibilityViolations(page, "workspace switcher");
  });

  test("navigation drawer on small screens", async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== "mobile", "drawer only");
    await loginAndLand(page, ACCOUNTS.agent);
    await openNavigationIfNeeded(page);
    await expectNoAccessibilityViolations(page, "navigation drawer");
  });

  test("collapsed sidebar", async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== "desktop", "desktop sidebar only");
    await loginAndLand(page, ACCOUNTS.agent);
    await page.getByRole("button", { name: "Recolher menu lateral" }).click();
    await expect(page.getByRole("button", { name: "Expandir menu lateral" })).toBeVisible();
    await expectNoAccessibilityViolations(page, "collapsed sidebar");
    await page.getByRole("button", { name: "Expandir menu lateral" }).click();
  });

  test("reduced motion is respected", async ({ page }) => {
    await page.emulateMedia({ reducedMotion: "reduce" });
    await loginAndLand(page, ACCOUNTS.agent);
    // A control that normally animates its colors.
    const control = usesDrawer(page)
      ? page.getByRole("button", { name: "Abrir menu de navegação" })
      : page.getByRole("button", { name: "Recolher menu lateral" });
    const duration = await control.evaluate((element) => getComputedStyle(element).transitionDuration);
    expect(Number.parseFloat(duration)).toBeLessThan(0.02);

    await page.emulateMedia({ reducedMotion: "no-preference" });
    const normal = await control.evaluate((element) => getComputedStyle(element).transitionDuration);
    expect(Number.parseFloat(normal)).toBeGreaterThan(0.05);
  });
});
