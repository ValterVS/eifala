import { expect, test } from "@playwright/test";
import {
  ACCOUNTS,
  WORKSPACE_URL,
  expectInsideViewport,
  expectNoHorizontalScroll,
  loginAndLand,
  openAccountMenu,
  openNavigationIfNeeded,
  openWorkspace,
  screenshot,
  usesDrawer,
  workspaceIdFrom,
} from "./support";

test.describe("application shell", () => {
  test("overview shows only real data of the workspace in the URL", async ({ page }, testInfo) => {
    await loginAndLand(page, ACCOUNTS.agent);
    const main = page.getByRole("main");

    await expect(page.getByRole("heading", { name: "Olá, Bruna", level: 1 })).toBeVisible();
    await expect(main).toContainText("Você está em Clínica Aurora como Atendente.");
    await expect(main.getByText(ACCOUNTS.agent)).toBeVisible();
    await expect(main.getByText("1 empresa")).toBeVisible();
    // Honest empty state instead of invented indicators.
    await expect(main.getByRole("heading", { name: "A central de atendimento ainda não está disponível" })).toBeVisible();
    await expect(main.getByText(/^\d+%$|tempo médio|leads|receita|taxa de/i)).toHaveCount(0);
    await expect(page.getByRole("navigation", { name: "Trilha de navegação" })).toContainText("Visão geral");
    await expectNoHorizontalScroll(page);
    await screenshot(page, testInfo, "overview");
  });

  test("navigation marks the active page and offers no fake or broken links", async ({ page }) => {
    await loginAndLand(page, ACCOUNTS.agent);
    const workspacePath = new URL(page.url()).pathname;
    await openNavigationIfNeeded(page);

    const navigation = page.getByRole("navigation", { name: "Principal" });
    const overview = navigation.getByRole("link", { name: "Visão geral", exact: true });
    await expect(overview).toHaveAttribute("aria-current", "page");
    await expect(overview).toHaveAttribute("href", workspacePath);
    // Planned modules are listed as "Em breve", never as links or buttons.
    const upcoming = page.getByRole("list", { name: "Em breve" });
    await expect(upcoming).toContainText("Atendimentos");
    await expect(upcoming.getByRole("link")).toHaveCount(0);
    await expect(upcoming.getByRole("button")).toHaveCount(0);
    await expect(navigation.getByRole("link")).toHaveCount(1);

    // Every link rendered in the shell answers without error.
    const hrefs = await page.locator("a[href^='/']").evaluateAll((links) =>
      [...new Set(links.map((link) => link.getAttribute("href")!))],
    );
    expect(hrefs.length).toBeGreaterThan(0);
    for (const href of hrefs) {
      const response = await page.request.get(href);
      expect(response.status(), href).toBeLessThan(400);
    }
  });

  test("skip link moves focus to the main content", async ({ page }) => {
    await loginAndLand(page, ACCOUNTS.agent);
    // From a full page load (after a client-side navigation the starting point of Tab is the old page's).
    await page.reload();
    await page.keyboard.press("Tab");
    const skip = page.getByRole("link", { name: "Pular para o conteúdo" });
    await expect(skip).toBeFocused();
    await expect(skip).toBeVisible();
    await page.keyboard.press("Enter");
    await expect(page.locator("main#conteudo")).toBeFocused();
  });

  test("account menu shows the real account, closes with Escape and returns focus", async ({ page }, testInfo) => {
    await loginAndLand(page, ACCOUNTS.agent);
    await openAccountMenu(page);
    const menu = page.getByRole("group", { name: "Conta" });

    await expect(menu).toContainText("Bruna Atendente");
    await expect(menu).toContainText(ACCOUNTS.agent);
    await expect(menu).toContainText("Atendente em Clínica Aurora");
    // Single workspace: no switch action; no profile or password actions without a backend.
    await expect(menu.getByRole("link", { name: "Trocar de empresa" })).toHaveCount(0);
    await expect(menu.getByText(/perfil|senha|preferências|configurações/i)).toHaveCount(0);
    await expect(menu.getByRole("button", { name: "Sair" })).toBeFocused();
    await expectInsideViewport(page, menu);
    if (!usesDrawer(page)) await screenshot(page, testInfo, "account-menu");

    await page.keyboard.press("Escape");
    await expect(menu).toBeHidden();
    await expect(page.getByRole("button", { name: /Menu da conta/ })).toBeFocused();
  });

  test("single-workspace user has no workspace switcher control", async ({ page }) => {
    await loginAndLand(page, ACCOUNTS.agent);
    await openNavigationIfNeeded(page);
    const navigationRoot = usesDrawer(page) ? page.getByRole("dialog", { name: "Menu de navegação" }) : page.getByRole("complementary", { name: "Menu lateral" });
    await expect(navigationRoot).toContainText(/Empresa atual:\s*\w*Clínica Aurora/);
    await expect(page.getByRole("button", { name: /Trocar de empresa/ })).toHaveCount(0);
  });

  test("desktop sidebar collapses, keeps names accessible and remembers the choice", async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== "desktop", "the sidebar is a drawer on small screens");
    await loginAndLand(page, ACCOUNTS.agent);
    const sidebar = page.getByRole("complementary", { name: "Menu lateral" });
    const toggle = page.getByRole("button", { name: "Recolher menu lateral" });
    await expect(toggle).toHaveAttribute("aria-expanded", "true");
    const expandedWidth = (await sidebar.boundingBox())!.width;

    await toggle.click();
    const expand = page.getByRole("button", { name: "Expandir menu lateral" });
    await expect(expand).toHaveAttribute("aria-expanded", "false");
    await expect.poll(async () => (await sidebar.boundingBox())!.width).toBeLessThan(80);
    expect(expandedWidth).toBeGreaterThan(230);
    // The link keeps its accessible name; a tooltip shows it on hover.
    const overview = sidebar.getByRole("link", { name: "Visão geral", exact: true });
    await overview.hover();
    await expect(sidebar.getByText("Visão geral", { exact: true }).last()).toBeVisible();
    await expect(page.getByRole("list", { name: "Em breve" })).toHaveCount(0);
    await screenshot(page, testInfo, "sidebar-collapsed");

    await page.reload();
    await expect(page.getByRole("button", { name: "Expandir menu lateral" })).toBeVisible();
    await page.getByRole("button", { name: "Expandir menu lateral" }).click();
    await expect(page.getByRole("button", { name: "Recolher menu lateral" })).toBeVisible();
  });

  test("mobile navigation drawer traps nothing, closes with Escape and returns focus", async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== "mobile", "the drawer exists only on small screens");
    await loginAndLand(page, ACCOUNTS.agent);
    const opener = page.getByRole("button", { name: "Abrir menu de navegação" });
    await expect(page.getByRole("complementary", { name: "Menu lateral" })).toBeHidden();

    await opener.click();
    const drawer = page.getByRole("dialog", { name: "Menu de navegação" });
    await expect(drawer).toBeVisible();
    await expect(drawer.getByRole("button", { name: "Fechar menu" })).toBeFocused();
    await expect(drawer.getByRole("link", { name: "Visão geral", exact: true })).toHaveAttribute("aria-current", "page");
    await expectInsideViewport(page, drawer);
    await screenshot(page, testInfo, "navigation");

    await page.keyboard.press("Escape");
    await expect(drawer).toBeHidden();
    await expect(opener).toBeFocused();

    await opener.click();
    await drawer.getByRole("button", { name: "Fechar menu" }).click();
    await expect(drawer).toBeHidden();

    await opener.click();
    await drawer.getByRole("link", { name: "Visão geral", exact: true }).click();
    await expect(drawer).toBeHidden();
  });

  test("forms stay usable on small screens", async ({ page }) => {
    await page.setViewportSize({ width: 360, height: 800 });
    await page.goto("/login");
    for (const control of [page.getByLabel("E-mail"), page.getByLabel("Senha", { exact: true }), page.getByRole("button", { name: "Entrar", exact: true })]) {
      await expectInsideViewport(page, control);
      expect((await control.boundingBox())!.height).toBeGreaterThanOrEqual(40);
    }
    await expectNoHorizontalScroll(page);
  });
});

test.describe("workspace context", () => {
  test("switcher changes company through the backend and leaves nothing of the previous one", async ({ page }, testInfo) => {
    await openWorkspace(page, ACCOUNTS.multi, "Clínica Aurora");
    const auroraUrl = page.url();
    await openNavigationIfNeeded(page);

    const trigger = page.getByRole("button", { name: /Trocar de empresa\. Empresa atual: Clínica Aurora/ });
    await trigger.click();
    const switcher = page.getByRole("group", { name: "Trocar de empresa" });
    await expect(switcher.locator("[aria-current='true']")).toContainText("Clínica Aurora");
    await expectInsideViewport(page, switcher);
    if (!usesDrawer(page)) await screenshot(page, testInfo, "workspace-switcher");

    await switcher.getByRole("button", { name: /Entrar em Oficina Boa Vista/ }).click();
    await expect(page).not.toHaveURL(auroraUrl);
    await expect(page).toHaveURL(WORKSPACE_URL);
    const main = page.getByRole("main");
    await expect(main).toContainText("Você está em Oficina Boa Vista como Atendente.");
    await expect(main).not.toContainText("Clínica Aurora");
    await expect(page.getByRole("navigation", { name: "Trilha de navegação" })).not.toContainText("Clínica Aurora");
  });

  test("two tabs keep working on their own company", async ({ page, context }) => {
    await openWorkspace(page, ACCOUNTS.multi, "Clínica Aurora");
    const auroraUrl = page.url();

    // Second tab of the same browser (same session) switches to the other company.
    const secondTab = await context.newPage();
    await secondTab.goto("/select-workspace");
    await secondTab.getByRole("button", { name: /Entrar em Oficina Boa Vista/ }).click();
    await expect(secondTab).toHaveURL(WORKSPACE_URL);
    await expect(secondTab.getByRole("main")).toContainText("Oficina Boa Vista como Atendente");

    // The first tab still shows, and acts on, the company in its own URL, with its own role.
    await page.reload();
    expect(page.url()).toBe(auroraUrl);
    await expect(page.getByRole("main")).toContainText("Clínica Aurora como Proprietário(a)");
    await expect(page.getByRole("main")).not.toContainText("Oficina Boa Vista");

    // Only the entry point follows the session's last choice.
    await page.goto("/app");
    await expect(page).toHaveURL(secondTab.url());
    await secondTab.close();
  });

  test("a company the user cannot access is refused and never rendered", async ({ page, browser }) => {
    // Find the id of a company the agent does not belong to, through a user who does.
    const ownerContext = await browser.newContext();
    const ownerPage = await ownerContext.newPage();
    await openWorkspace(ownerPage, ACCOUNTS.multi, "Oficina Boa Vista");
    const foreignId = workspaceIdFrom(ownerPage);
    await ownerContext.close();

    await loginAndLand(page, ACCOUNTS.agent);
    const response = await page.goto(`/app/${foreignId}`);
    expect(response?.status()).toBeLessThan(500);
    await expect(page).toHaveURL(/\/select-workspace\?acesso=indisponivel$/);
    await expect(page.getByText("Essa empresa não está disponível")).toBeVisible();
    await expect(page.getByText("Oficina Boa Vista")).toHaveCount(0);

    // Malformed ids are a real 404, decided before anything is rendered or asked to the backend.
    const malformed = await page.request.get("/app/nao-e-uma-empresa");
    expect(malformed.status()).toBe(404);
    expect(await malformed.text()).not.toContain("Olá,");
  });
});

test.describe("responsive layout", () => {
  const viewports = [
    { width: 1920, height: 1080 },
    { width: 1440, height: 900 },
    { width: 1280, height: 720 },
    { width: 1024, height: 768 },
    { width: 768, height: 1024 },
    { width: 390, height: 844 },
    { width: 360, height: 800 },
  ];

  test("long names never overflow and menus stay inside the viewport", async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== "desktop", "iterates every viewport itself");
    test.setTimeout(90_000);
    await openWorkspace(page, ACCOUNTS.longNames, "Associação Comunitária de Desenvolvimento Sustentável do Vale do Jequitinhonha");

    for (const viewport of viewports) {
      await page.setViewportSize(viewport);
      await page.reload();
      await expect(page.getByRole("heading", { name: "Olá, Maria", level: 1 })).toBeVisible();
      await expectNoHorizontalScroll(page);

      await openAccountMenu(page);
      await expectInsideViewport(page, page.getByRole("group", { name: "Conta" }));
      await page.keyboard.press("Escape");
      if (usesDrawer(page)) await page.keyboard.press("Escape");

      const name = `${viewport.width}x${viewport.height}`;
      await screenshot(page, testInfo, `responsive-${name}-overview`, { fullName: true });
      if (viewport.width === 768) await screenshot(page, testInfo, "tablet-overview", { fullName: true });
    }
  });

  test("overview adapts on mobile", async ({ page }, testInfo) => {
    test.skip(testInfo.project.name !== "mobile", "mobile layout");
    await openWorkspace(page, ACCOUNTS.multi, "Clínica Aurora");
    await expect(page.getByRole("button", { name: "Abrir menu de navegação" })).toBeVisible();
    await expectNoHorizontalScroll(page);
    await screenshot(page, testInfo, "overview");
  });
});
