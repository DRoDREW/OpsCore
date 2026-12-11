import { expect, test } from "@playwright/test";
import { apiBaseURL, ensureAccount, signIn } from "./helpers";

test("creates a maintenance request and reads it back after navigation reload", async ({
  page,
  request,
}) => {
  const account = await ensureAccount(request, "phase5-maintenance@opscore.test", "Phase Five Maintenance");
  const unauthorized = await request.get(
    `${apiBaseURL}/api/v1/organizations/${account.organizationId}/maintenance-requests`,
  );
  expect(unauthorized.status()).toBe(401);

  await signIn(page, account.email);
  await page.goto(`/organizations/${account.organizationId}/maintenance-requests`);
  await page.getByRole("button", { name: "Buat permintaan" }).click();
  const requestTitle = `E2E pump inspection ${Date.now()}`;
  await page.getByLabel("Judul").fill(requestTitle);
  await page.getByLabel("Deskripsi").fill("Inspect pump vibration and confirm persisted request.");
  await page.getByLabel("Kategori").fill("Mechanical");
  await page.getByLabel("Prioritas").selectOption("HIGH");
  await page.getByRole("button", { name: "Kirim permintaan" }).click();

  await expect(page.getByRole("status")).toContainText("berhasil diajukan");
  await expect(page.getByRole("cell", { name: requestTitle })).toBeVisible();
  await page.reload();
  await expect(page.getByRole("cell", { name: requestTitle })).toBeVisible();
  await expect(page.getByRole("row", { name: new RegExp(requestTitle) })).toContainText("HIGH");
});
