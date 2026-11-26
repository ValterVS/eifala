import { expect, test } from "@playwright/test";
import {
  ACCOUNTS,
  SESSION_COOKIE,
  WORKSPACE_URL,
  expectNoHorizontalScroll,
  formAlert,
  login,
  loginAndLand,
  openAccountMenu,
  password,
  rateLimitedAccount,
  screenshot,
} from "./support";

test.describe("login page", () => {
  test("is accessible by keyboard, labelled and fits the viewport", async ({ page }, testInfo) => {
    await page.goto("/login");

    await expect(page.getByRole("heading", { name: "Entrar", level: 1 })).toBeVisible();
    await expect(page.getByRole("img", { name: "Ei, fala!" }).first()).toBeVisible();
    await expect(page.getByLabel("E-mail")).toHaveAttribute("autocomplete", "username");
    await expect(page.getByLabel("Senha", { exact: true })).toHaveAttribute("type", "password");
    await expectNoHorizontalScroll(page);

    // Tab order: e-mail, password, show/hide, submit.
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
    await expect(page.getByLabel("E-mail")).toHaveAttribute("aria-invalid", "true");
    await expect(page).toHaveURL(/\/login$/);
    await screenshot(page, testInfo, "login-error");

    await login(page, "ninguem@e2e.eifala.test", "senha-incorreta-123");
    await expect(formAlert(page)).toHaveText("E-mail ou senha inválidos.");
  });

  test("asks for both fields before contacting the server", async ({ page }) => {
    await page.goto("/login");
    await page.getByRole("button", { name: "Entrar", exact: true }).click();
    await expect(formAlert(page)).toHaveText("Preencha o e-mail e a senha.");
  });
});

test.describe("authenticated flow", () => {
  test("single-workspace user goes straight to their workspace overview", async ({ page }) => {
    await loginAndLand(page, ACCOUNTS.agent);

    await expect(page.getByRole("heading", { name: "Olá, Bruna", level: 1 })).toBeVisible();
    await expect(page.getByRole("main")).toContainText("Clínica Aurora");
    await expect(page.getByRole("main").getByText("Atendente", { exact: true })).toBeVisible();
    await expect(page.getByText("Ver os dados da empresa")).toBeVisible();
    await expectNoHorizontalScroll(page);
  });

  test("multi-workspace user chooses a company and sees their own role in it", async ({ page }, testInfo) => {
    await loginAndLand(page, ACCOUNTS.multi, /\/select-workspace$/);
    const list = page.getByRole("list", { name: "Empresas disponíveis" });
    await expect(list.getByRole("listitem")).toHaveCount(2);
    await expect(list).toContainText("Clínica Aurora");
    await expect(list).toContainText("Oficina Boa Vista");
    await expectNoHorizontalScroll(page);
    await screenshot(page, testInfo, "select-workspace");

    await page.getByRole("button", { name: "Entrar em Clínica Aurora" }).click();
    await expect(page).toHaveURL(WORKSPACE_URL);
    await expect(page.getByRole("main").getByText("Proprietário(a)", { exact: true })).toBeVisible();

    // The selection page marks the company used last.
    await page.goto("/select-workspace");
    await expect(page.getByRole("button", { name: /Entrar em Clínica Aurora/ })).toContainText("Última usada");
    await page.getByRole("button", { name: /Entrar em Oficina Boa Vista/ }).click();
    await expect(page).toHaveURL(WORKSPACE_URL);
    await expect(page.getByRole("main")).toContainText("Oficina Boa Vista");
    await expect(page.getByRole("main").getByText("Atendente", { exact: true })).toBeVisible();
  });

  test("user without any workspace sees an empty state and no operational access", async ({ page }, testInfo) => {
    await loginAndLand(page, ACCOUNTS.noWorkspace, /\/select-workspace$/);

    await expect(page.getByRole("heading", { name: "Nenhuma empresa disponível" })).toBeVisible();
    await expect(page.getByRole("button", { name: /Entrar em/ })).toHaveCount(0);
    await screenshot(page, testInfo, "empty-state");

    await page.goto("/app");
    await expect(page).toHaveURL(/\/select-workspace$/);
  });

  test("logout from the account menu ends the session on the server", async ({ page, context }) => {
    await loginAndLand(page, ACCOUNTS.agent);

    await openAccountMenu(page);
    await page.getByRole("button", { name: "Sair" }).click();
    await expect(page).toHaveURL(/\/login$/);
    expect((await context.cookies()).some((cookie) => cookie.name === SESSION_COOKIE)).toBe(false);

    await page.goto("/app");
    await expect(page).toHaveURL(/\/login$/);
  });

  test("a session invalidated on the server cannot be reused", async ({ page, context }) => {
    await loginAndLand(page, ACCOUNTS.agent);
    const workspacePage = page.url();
    const stolen = (await context.cookies()).filter((cookie) => cookie.name === SESSION_COOKIE);
    expect(stolen).toHaveLength(1);

    await openAccountMenu(page);
    await page.getByRole("button", { name: "Sair" }).click();
    await expect(page).toHaveURL(/\/login$/);
    await context.addCookies(stolen);

    await page.goto(workspacePage);
    await expect(page).toHaveURL(/\/login\?sessao=encerrada$/);
    await expect(page.getByText("Sua sessão terminou.")).toBeVisible();
    await expect(page.getByText("Clínica Aurora")).toHaveCount(0);
  });
});

test.describe("route protection", () => {
  test("protected pages without a session redirect before rendering anything", async ({ request }) => {
    for (const path of ["/app", "/app/7d3f4d1e-5c2b-4a8f-9e61-0f1b2c3d4e5f", "/select-workspace"]) {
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

  test("the local development cookie name is not a session in the production build", async ({ page, context, baseURL }) => {
    await context.addCookies([
      { name: "eifala_session", value: "Zm9yamFkbw==", domain: new URL(baseURL!).hostname, path: "/" },
    ]);

    const response = await page.request.get("/app", { maxRedirects: 0 });
    expect(response.status()).toBe(307);
    expect(response.headers().location).toMatch(/\/login$/);
  });
});

test.describe("cookies, CSRF and storage", () => {
  test("session cookie is HttpOnly, Secure, Lax and host-only; CSRF cookie is readable", async ({ page, context }) => {
    await loginAndLand(page, ACCOUNTS.agent);

    const cookies = await context.cookies();
    const session = cookies.find((cookie) => cookie.name === SESSION_COOKIE);
    const csrf = cookies.find((cookie) => cookie.name === "XSRF-TOKEN");
    expect(session).toMatchObject({ httpOnly: true, secure: true, sameSite: "Lax", path: "/", domain: "localhost" });
    expect(session?.expires).toBe(-1); // browser-session cookie
    expect(csrf).toMatchObject({ httpOnly: false, secure: true, sameSite: "Lax" });
    expect(cookies.some((cookie) => cookie.name === "eifala_session")).toBe(false);

    const documentCookies = await page.evaluate(() => document.cookie);
    expect(documentCookies).not.toContain(SESSION_COOKIE);
  });

  test("nothing about the session is kept in localStorage or sessionStorage", async ({ page, context }) => {
    await loginAndLand(page, ACCOUNTS.agent);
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
    await loginAndLand(page, ACCOUNTS.agent);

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
    await expect(page.getByRole("heading", { name: "Olá, Bruna" })).toBeVisible();
  });

  test("authenticated responses are never cacheable", async ({ page }) => {
    await loginAndLand(page, ACCOUNTS.agent);

    for (const path of [new URL(page.url()).pathname, "/app", "/select-workspace"]) {
      const document = await page.request.get(path);
      expect(document.headers()["cache-control"], path).toMatch(/no-store/);
    }
    const bffResponse = await page.request.put("/api/auth/workspace", {
      headers: { Origin: new URL(page.url()).origin },
      data: {},
    });
    expect(bffResponse.headers()["cache-control"]).toMatch(/no-store/);
  });
});

test.describe("resilience", () => {
  test("repeated failures show the rate-limit message", async ({ page }, testInfo) => {
    const account = rateLimitedAccount(testInfo);
    for (let attempt = 0; attempt < 5; attempt++) {
      await login(page, account, `senha-errada-${attempt}-xyz`);
      await expect(formAlert(page)).toHaveText("E-mail ou senha inválidos.");
    }

    await login(page, account, password());

    await expect(formAlert(page)).toContainText("Muitas tentativas de acesso");
    await expect(page).toHaveURL(/\/login$/);
    await screenshot(page, testInfo, "login-rate-limited");
  });

  test("an unavailable backend is reported without breaking the page", async ({ page }, testInfo) => {
    await page.goto("http://localhost:13001/login");
    await page.getByLabel("E-mail").fill(ACCOUNTS.agent);
    await page.getByLabel("Senha", { exact: true }).fill(password());
    await page.getByRole("button", { name: "Entrar", exact: true }).click();

    await expect(formAlert(page)).toHaveText("Não foi possível conectar ao serviço. Tente novamente em instantes.");
    await screenshot(page, testInfo, "backend-unavailable");
  });
});
