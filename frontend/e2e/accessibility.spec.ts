import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { ensureAccount, signIn } from "./helpers";

test("login and organization dashboard meet WCAG 2.2 A/AA checks", async ({ page, request }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/login");
  await expect(page.getByRole("heading", { name: "Masuk ke akun" })).toBeVisible();
  const loginScan = await new AxeBuilder({ page })
    .withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa", "wcag22aa"])
    .analyze();
  expect(loginScan.violations).toEqual([]);

  const account = await ensureAccount(request, "phase5-auth@opscore.test", "Phase Five Accessibility");
  await signIn(page, account.email);
  const dashboardScan = await new AxeBuilder({ page })
    .withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa", "wcag22aa"])
    .analyze();
  expect(dashboardScan.violations).toEqual([]);
});
