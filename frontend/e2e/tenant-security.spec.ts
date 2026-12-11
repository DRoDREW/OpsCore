import { expect, test } from "@playwright/test";
import { apiBaseURL, ensureAccount } from "./helpers";

test("persists a request in its tenant and denies another tenant's organization", async ({ request }) => {
  const owner = await ensureAccount(request, "phase5-tenant-a@opscore.test", "Phase Five Tenant A");
  const other = await ensureAccount(request, "phase5-tenant-b@opscore.test", "Phase Five Tenant B");

  const unauthenticated = await request.get(
    `${apiBaseURL}/api/v1/organizations/${owner.organizationId}/maintenance-requests`,
  );
  expect(unauthenticated.status()).toBe(401);

  const created = await request.post(
    `${apiBaseURL}/api/v1/organizations/${owner.organizationId}/maintenance-requests`,
    {
      headers: { Authorization: `Bearer ${owner.accessToken}` },
      data: {
        title: `Tenant persistence ${Date.now()}`,
        description: "Created through the protected API.",
        category: "Electrical",
        priority: "MEDIUM",
      },
    },
  );
  expect(created.status()).toBe(200);
  const saved = (await created.json()) as { id: string; title: string };
  const readBack = await request.get(
    `${apiBaseURL}/api/v1/organizations/${owner.organizationId}/maintenance-requests/${saved.id}`,
    { headers: { Authorization: `Bearer ${owner.accessToken}` } },
  );
  expect(readBack.status()).toBe(200);
  expect(await readBack.json()).toMatchObject({ id: saved.id, title: saved.title });

  const crossTenant = await request.get(
    `${apiBaseURL}/api/v1/organizations/${other.organizationId}/maintenance-requests`,
    { headers: { Authorization: `Bearer ${owner.accessToken}` } },
  );
  expect([403, 404]).toContain(crossTenant.status());
});
