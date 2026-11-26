import { expect, test } from "@playwright/test";
import { ACCOUNTS, expectNoHorizontalScroll, formAlert, login, password, screenshot } from "./support";

const SESSION_COOKIE = "__Host-eifala_session";

test.describe("login page", () => {
  test("is accessible by keyboard, labelled and fits the viewport", async ({ page }, testInfo) => {
    await page.goto("/login");

    await expect(page.getByRole("heading", { name: "Entrar" })).toBeVisible();
    await expect(page.getByRole("link", { name: "Ei, fala!" })).toBeVisible();
    await expect(page.getByLabel("E-mail")).toHaveAttribute("autocomplete", "username");
    await expect(page.getByLabel("Senha", { exact: true })).toHaveAttribute("type", "password");
    await expectNoHorizontalScroll(page);

    // Tab order: brand link, e-mail, password, show/hide, submit.
    await page.keyboard.press("Tab");
    await page.keyboard.press("Tab");
    await expect(page.getByLabel("E-mail")).toBeFocused();
    const ring = await page.getByLabel("E-mail").evaluate((element) => getComputedStyle(element).boxShadow);
    expect(ring).not.toBe("none");
    await page.keyboard.press("Tab");
    await expect(page.getByLabel("Senha", { exact: true })).toBeFocused();
    await page.keyboard.press("Tab");
    await expect(page.getByRole("button", { name: "Mostrar senha" })).toBeFocused();
    await page.keyboard.press("Tab");
    await expect(page.getByRole("button", { name: "Entrar", exact: true })).toBeFocused();

    // No password recovery, sign-up or social login controls without a real implementation.
    await expect(page.getByText(/esqueci|cadastr|google|facebook/i)).toHaveCount(0);
    await screenshot(page, testInfo, "login");
  });

  test("toggles password visibility", async ({ page }) => {
    await page.goto("/login");
    const field = page.getByLabel("Senha", { exact: true });
    await field.fill("segredo de teste");

    await page.getByRole("button", { name: "Mostrar senha" }).click();
    await expect(field).toHaveAttribute("type", "text");
    await expect(page.getByRole("button", { name: "Ocultar senha" })).toHaveAttribute("aria-pressed", "true");

    await page.getByRole("button", { name: "Ocultar senha" }).click();
    await expect(field).toHaveAttribute("type", "password");
  });

  test("rejects invalid credentials with a generic message", async ({ page }, testInfo) => {
    await login(page, ACCOUNTS.agent, "senha-incorreta-123");

    await expect(formAlert(page)).toHaveText("E-mail ou senha inválidos.");
    await expect(page).toHaveURL(/\/login$/);
    await screenshot(page, testInfo, "login-error");

    await login(page, "ninguem@e2e.eifala.test", "senha-incorreta-123");
    await expect(formAlert(page)).toHaveText("E-mail ou senha inválidos.");
  });
});

test.describe("authenticated flow", () => {
  test("single-workspace user goes straight to the protected area", async ({ page }, testInfo) => {
    await login(page, ACCOUNTS.agent);

    await expect(page).toHaveURL(/\/app$/);
    await expect(page.getByRole("heading", { name: "Olá, Bruna Atendente" })).toBeVisible();
    await expect(page.getByText("Clínica Aurora")).toBeVisible();
    await expect(page.getByText("Atendente", { exact: true })).toBeVisible();
    await expect(page.getByText("Ver os dados da empresa")).toBeVisible();
    await expectNoHorizontalScroll(page);
    await screenshot(page, testInfo, "app");
  });

  test("multi-workspace user selects and switches companies with their own role in each", async ({ page }, testInfo) => {
    await login(page, ACCOUNTS.multi);
    await expect(page).toHaveURL(/\/select-workspace$/);
    const list = page.getByRole("list", { name: "Empresas disponíveis" });
    await expect(list.getByRole("listitem")).toHaveCount(2);
    await expect(list).toContainText("Clínica Aurora");
    await expect(list).toContainText("Oficina Boa Vista");
    await expectNoHorizontalScroll(page);
    await screenshot(page, testInfo, "select-workspace");

    await page.getByRole("button", { name: "Entrar em Clínica Aurora" }).click();
    await expect(page).toHaveURL(/\/app$/);
    const home = page.getByRole("region", { name: /Olá, Carla Gestora/ });
    await expect(home.getByText("Proprietário(a)")).toBeVisible();

    await page.getByRole("link", { name: "Trocar de empresa" }).click();
    await expect(page).toHaveURL(/\/select-workspace$/);
    await expect(page.getByText("Proprietário(a) · empresa atual")).toBeVisible();
    await page.getByRole("button", { name: "Entrar em Oficina Boa Vista" }).click();
    await expect(page).toHaveURL(/\/app$/);
    await expect(page.locator("header").filter({ hasText: "Empresa atual" }).getByText("Oficina Boa Vista")).toBeVisible();
    await expect(page.getByRole("region", { name: /Olá, Carla Gestora/ }).getByText("Atendente", { exact: true }))
      .toBeVisible();
  });

  test("user without any workspace sees an empty state and no operational access", async ({ page }, testInfo) => {
    await login(page, ACCOUNTS.noWorkspace);

    await expect(page).toHaveURL(/\/select-workspace$/);
    await expect(page.getByText("Nenhuma empresa disponível")).toBeVisible();
    await screenshot(page, testInfo, "no-workspace");

    await page.goto("/app");
    await expect(page).toHaveURL(/\/select-workspace$/);
  });

  test("logout ends the session on the server", async ({ page, context }) => {
    await login(page, ACCOUNTS.agent);
    await expect(page).toHaveURL(/\/app$/);

    await page.getByRole("button", { name: "Sair" }).click();
    await expect(page).toHaveURL(/\/login$/);
    expect((await context.cookies()).some((cookie) => cookie.name === SESSION_COOKIE)).toBe(false);

    await page.goto("/app");
    await expect(page).toHaveURL(/\/login$/);
  });

  test("a session invalidated on the server cannot be reused", async ({ page, context }) => {
    await login(page, ACCOUNTS.agent);
    await expect(page).toHaveURL(/\/app$/);
    const stolen = (await context.cookies()).filter((cookie) => cookie.name === SESSION_COOKIE);
    expect(stolen).toHaveLength(1);

    await page.getByRole("button", { name: "Sair" }).click();
    await expect(page).toHaveURL(/\/login$/);
    await context.addCookies(stolen);

    await page.goto("/app");
    await expect(page).toHaveURL(/\/login\?sessao=encerrada$/);
    await expect(page.getByText("Sua sessão terminou.")).toBeVisible();
  });
});

test.describe("route protection", () => {
  test("protected pages without a session redirect before rendering anything", async ({ request }) => {
    for (const path of ["/app", "/select-workspace"]) {
      const response = await request.get(path, { maxRedirects: 0 });
      expect(response.status()).toBe(307);
      expect(response.headers().location).toMatch(/\/login$/);
      expect(await response.text()).not.toContain("Olá,");
    }
  });

  test("an invalid session cookie never shows protected content", async ({ page, context, baseURL }) => {
    await context.addCookies([
      { name: SESSION_COOKIE, value: "Zm9yamFkbw==", domain: new URL(baseURL!).hostname, path: "/", secure: true },
    ]);

    await page.goto("/app");

    await expect(page).toHaveURL(/\/login\?sessao=encerrada$/);
    await expect(page.getByText("Olá,")).toHaveCount(0);
  });
});

test.describe("cookies, CSRF and storage", () => {
  test("session cookie is HttpOnly, Secure, Lax and host-only; CSRF cookie is readable", async ({ page, context }) => {
    await login(page, ACCOUNTS.agent);
    await expect(page).toHaveURL(/\/app$/);

    const cookies = await context.cookies();
    const session = cookies.find((cookie) => cookie.name === SESSION_COOKIE);
    const csrf = cookies.find((cookie) => cookie.name === "XSRF-TOKEN");
    expect(session).toMatchObject({ httpOnly: true, secure: true, sameSite: "Lax", path: "/", domain: "localhost" });
    expect(session?.expires).toBe(-1); // browser-session cookie
    expect(csrf).toMatchObject({ httpOnly: false, secure: true, sameSite: "Lax" });

    const documentCookies = await page.evaluate(() => document.cookie);
    expect(documentCookies).not.toContain(SESSION_COOKIE);
  });

  test("nothing about the session is kept in localStorage or sessionStorage", async ({ page, context }) => {
    await login(page, ACCOUNTS.agent);
    await expect(page).toHaveURL(/\/app$/);
    const session = (await context.cookies()).find((cookie) => cookie.name === SESSION_COOKIE);

    const storage = await page.evaluate(() => ({
      local: JSON.stringify({ ...window.localStorage }),
      session: JSON.stringify({ ...window.sessionStorage }),
    }));

    expect(storage.local).not.toContain(session!.value);
    expect(storage.session).not.toContain(session!.value);
    expect(storage.local).not.toMatch(/token|session|password/i);
    expect(storage.session).not.toMatch(/token|session|password/i);
  });

  test("state-changing BFF requests need the CSRF token and the application's own origin", async ({ page, baseURL }) => {
    await login(page, ACCOUNTS.agent);
    await expect(page).toHaveURL(/\/app$/);

    const withoutToken = await page.request.post("/api/auth/logout", { headers: { Origin: baseURL! } });
    expect(withoutToken.status()).toBe(403);
    expect(await withoutToken.text()).toContain("urn:eifala:problem:csrf");

    const wrongToken = await page.request.post("/api/auth/logout", {
      headers: { Origin: baseURL!, "X-XSRF-TOKEN": "token-forjado" },
    });
    expect(wrongToken.status()).toBe(403);

    const csrf = (await page.context().cookies()).find((cookie) => cookie.name === "XSRF-TOKEN")!.value;
    const crossOrigin = await page.request.post("/api/auth/logout", {
      headers: { Origin: "https://site-malicioso.example", "X-XSRF-TOKEN": csrf },
    });
    expect(crossOrigin.status()).toBe(403);
    expect(await crossOrigin.text()).toContain("origin-rejected");

    // The session survived every rejected attempt.
    await page.reload();
    await expect(page.getByRole("heading", { name: "Olá, Bruna Atendente" })).toBeVisible();
  });

  test("authenticated responses are never cacheable", async ({ page }) => {
    await login(page, ACCOUNTS.agent);
    await expect(page).toHaveURL(/\/app$/);

    const document = await page.request.get("/app");
    expect(document.headers()["cache-control"]).toMatch(/no-store/);
    const bffResponse = await page.request.put("/api/auth/workspace", {
      headers: { Origin: new URL(page.url()).origin },
      data: {},
    });
    expect(bffResponse.headers()["cache-control"]).toMatch(/no-store/);
  });
});

test.describe("resilience", () => {
  test("repeated failures show the rate-limit message", async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== "desktop", "the account stays limited for 15 minutes");
    for (let attempt = 0; attempt < 5; attempt++) {
      await login(page, ACCOUNTS.rateLimited, `senha-errada-${attempt}-xyz`);
      await expect(formAlert(page)).toHaveText("E-mail ou senha inválidos.");
    }

    await login(page, ACCOUNTS.rateLimited, password());

    await expect(formAlert(page)).toContainText("Muitas tentativas de acesso");
    await expect(page).toHaveURL(/\/login$/);
    await screenshot(page, testInfo, "login-rate-limited");
  });

  test("an unavailable backend is reported without breaking the page", async ({ page }, testInfo) => {
    await page.goto("http://localhost:13001/login");
    await page.getByLabel("E-mail").fill(ACCOUNTS.agent);
    await page.getByLabel("Senha", { exact: true }).fill(password());
    await page.getByRole("button", { name: "Entrar", exact: true }).click();

    await expect(formAlert(page)).toHaveText(
      "Não foi possível conectar ao serviço. Tente novamente em instantes.",
    );
    await screenshot(page, testInfo, "backend-unavailable");
  });
});
