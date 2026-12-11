import { expect, test } from "@playwright/test";
import { ensureAccount, testPassword } from "./helpers";

test("rejects invalid credentials and signs an active user into their organization", async ({
  page,
  request,
}) => {
  const account = await ensureAccount(request, "phase5-auth@opscore.test", "Phase Five Auth");
  await page.goto("/login");
  await page.getByLabel("Email").fill(account.email);
  const passwordInput = page.locator('input[name="password"]');
  await passwordInput.fill(`${testPassword}-invalid`);
  await page.getByRole("button", { name: "Masuk" }).click();
  await expect(page.getByText("Email or password is incorrect.", { exact: true })).toBeVisible();

  await passwordInput.fill(testPassword);
  await page.getByRole("button", { name: "Masuk" }).click();
  await expect(page).toHaveURL(new RegExp(`/organizations/${account.organizationId}/dashboard$`));
  await expect(page.getByRole("heading", { name: "Ringkasan operasi" })).toBeVisible();
});
