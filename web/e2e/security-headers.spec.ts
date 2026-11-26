import { expect, test } from "@playwright/test";
import {
  ACCOUNTS,
  cspViolations,
  login,
  loginAndLand,
  openAccountMenu,
  openWorkspace,
  trackCspViolations,
} from "./support";

function directives(policy: string): Map<string, string> {
  return new Map(
    policy
      .split(";")
      .map((part) => part.trim())
      .filter(Boolean)
      .map((part) => {
        const [name, ...values] = part.split(/\s+/);
        return [name, values.join(" ")];
      }),
  );
}

test.describe("content security policy", () => {
  test("every page gets a strict, per-request nonce policy", async ({ request }) => {
    const first = await request.get("/login");
    const second = await request.get("/login");
    const policy = first.headers()["content-security-policy"];
    expect(policy).toBeTruthy();

    const parsed = directives(policy);
    const nonce = parsed.get("script-src")!.match(/'nonce-([^']+)'/)?.[1];
    expect(nonce).toBeTruthy();
    expect(second.headers()["content-security-policy"]).not.toContain(nonce!);
    expect(parsed.get("script-src")).toContain("'strict-dynamic'");
    expect(parsed.get("script-src")).not.toMatch(/unsafe-inline|unsafe-eval|\*/);
    expect(parsed.get("style-src")).not.toMatch(/unsafe-inline|\*/);
    expect(parsed.get("default-src")).toBe("'self'");
    expect(parsed.get("object-src")).toBe("'none'");
    expect(parsed.get("base-uri")).toBe("'none'");
    expect(parsed.get("frame-ancestors")).toBe("'none'");
    expect(parsed.get("form-action")).toBe("'self'");
    expect(parsed.get("connect-src")).toBe("'self'");
    expect(policy).not.toContain("http://");
    expect(policy).not.toContain("https://");

    // Every script in the HTML carries this response's nonce.
    const html = await first.text();
    const scripts = html.match(/<script\b[^>]*>/g) ?? [];
    expect(scripts.length).toBeGreaterThan(0);
    for (const script of scripts) expect(script).toContain(`nonce="${nonce}"`);
  });

  test("other security headers are present, and HSTS is not sent over local HTTP", async ({ request }) => {
    const response = await request.get("/login");
    const headers = response.headers();
    expect(headers["x-content-type-options"]).toBe("nosniff");
    expect(headers["x-frame-options"]).toBe("DENY");
    expect(headers["referrer-policy"]).toBe("same-origin");
    expect(headers["cross-origin-opener-policy"]).toBe("same-origin");
    expect(headers["permissions-policy"]).toContain("camera=()");
    expect(headers["strict-transport-security"]).toBeUndefined();
    expect(headers["x-powered-by"]).toBeUndefined();

    const api = await request.get("/api/auth/csrf");
    expect(api.headers()["content-security-policy"]).toBe("default-src 'none'; frame-ancestors 'none'");
  });

  test("real login, navigation, switching and logout run without any policy violation", async ({ page }) => {
    await trackCspViolations(page);
    await login(page, ACCOUNTS.multi, "senha-incorreta-123");
    await expect(page.locator("main").getByRole("alert")).toBeVisible();
    expect(await cspViolations(page)).toEqual([]);

    await openWorkspace(page, ACCOUNTS.multi, "Clínica Aurora");
    expect(await cspViolations(page)).toEqual([]);
    await page.goto("/select-workspace");
    await page.getByRole("button", { name: /Entrar em Oficina Boa Vista/ }).click();
    await expect(page.getByRole("main")).toContainText("Oficina Boa Vista");
    expect(await cspViolations(page)).toEqual([]);

    await openAccountMenu(page);
    await page.getByRole("button", { name: "Sair" }).click();
    await expect(page).toHaveURL(/\/login$/);
    expect(await cspViolations(page)).toEqual([]);
  });

  test("scripts injected into the page are blocked by the browser", async ({ page }) => {
    await trackCspViolations(page);
    await loginAndLand(page, ACCOUNTS.agent);
    const workspacePage = page.url();

    // Simulates stored XSS: the server's HTML arrives with an extra inline <script> and an inline event
    // handler, neither carrying the response's nonce.
    await page.route(workspacePage, async (route) => {
      const response = await route.fetch();
      const html = (await response.text()).replace(
        "<body",
        '<script>window.__injected = true;</script><img src="/nao-existe.png" onerror="window.__handler = true" alt=""><body',
      );
      await route.fulfill({ response, body: html });
    });
    await page.goto(workspacePage);
    await expect(page.getByRole("heading", { name: "Olá, Bruna" })).toBeVisible();

    const ran = await page.evaluate(() => {
      const scope = window as unknown as { __injected?: boolean; __handler?: boolean };
      return { script: scope.__injected === true, handler: scope.__handler === true };
    });
    expect(ran).toEqual({ script: false, handler: false });
    const violations = await cspViolations(page);
    expect(violations.some((violation) => violation.startsWith("script-src-elem"))).toBe(true);
    expect(violations.some((violation) => violation.startsWith("script-src-attr"))).toBe(true);
  });
});
