import { expect, type APIRequestContext, type Page } from "@playwright/test";

export const apiBaseURL = process.env.E2E_API_URL ?? "http://127.0.0.1:8080";
export const testPassword = "Local-E2E-Password-2026!";

export type TestAccount = {
  email: string;
  organizationId: string;
  accessToken: string;
};

export async function ensureAccount(
  request: APIRequestContext,
  email: string,
  organizationName: string,
): Promise<TestAccount> {
  const credentials = { email, password: testPassword };
  let login = await request.post(`${apiBaseURL}/api/v1/auth/login`, { data: credentials });

  if (login.status() === 401) {
    const registration = await request.post(`${apiBaseURL}/api/v1/auth/register`, {
      data: {
        ...credentials,
        fullName: "Phase Five E2E",
        organizationName,
      },
    });
    expect(registration.status(), await registration.text()).toBe(201);
    login = await request.post(`${apiBaseURL}/api/v1/auth/login`, { data: credentials });
  }

  expect(login.status()).toBe(200);
  const session = (await login.json()) as { accessToken: string };
  const organizations = await request.get(`${apiBaseURL}/api/v1/me/organizations`, {
    headers: { Authorization: `Bearer ${session.accessToken}` },
  });
  expect(organizations.status()).toBe(200);
  const memberships = (await organizations.json()) as Array<{ id: string }>;
  expect(memberships.length).toBeGreaterThan(0);

  return {
    email,
    organizationId: memberships[0].id,
    accessToken: session.accessToken,
  };
}

export async function signIn(page: Page, email: string) {
  await page.goto("/login");
  await page.getByLabel("Email").fill(email);
  await page.locator('input[name="password"]').fill(testPassword);
  await page.getByRole("button", { name: "Masuk" }).click();
  await expect(page.getByRole("heading", { name: "Ringkasan operasi" })).toBeVisible();
}
