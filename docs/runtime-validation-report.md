# Runtime Validation Report

**Updated**: 2026-12-12
**Target**: `C:\Users\HYPE AMD\OpsCore`
**Strategy basis**: `docs/PRD.md` (Phase 5 criteria, user journeys, security and persistence verification) and `docs/development-setup.md`. No standalone testing-strategy artifact was present.

## Summary

| Step | Status | Exit code | Details |
|---|---|---:|---|
| Backend integration/unit tests | PASS | 0 | `backend\mvnw.cmd clean test`: 9 tests passed; PostgreSQL and Redis Testcontainers started, Flyway V1-V3 and JPA validation passed. |
| Frontend unit tests | PASS | 0 | `npm test`: 3 tests passed; `npm audit --audit-level=high`: 0 vulnerabilities. |
| Frontend lint/typecheck/build | PASS | 0 | `npm run lint`, `npm run typecheck`, and `npm run build` completed successfully. |
| Container build and startup | PASS | 0 | Backend and standalone frontend images built and ran non-root; application/data health checks passed, and MinIO-compatible Silo was reachable on its health endpoint. Host ports were loopback-only. |
| Browser/API E2E and accessibility | PASS | 0 | `npm run test:e2e`: all 4 Playwright flows passed on Chromium; axe found no WCAG 2.2 A/AA violations on login and dashboard. |
| Patched image rebuild and runtime | PASS | 0 | Backend/frontend images rebuilt; both health checks passed, and frontend continued running as `nextjs` after npm/npx were removed from its runtime image. |
| Trivy HIGH/CRITICAL image scan | PASS | 0 | Backend and frontend images each reported 0 HIGH/CRITICAL findings with `--ignore-unfixed`. |
| Post-rebuild browser/API E2E | PASS | 0 | All 4 Playwright flows passed against the rebuilt containers. |
| Security flows | PASS | 0 | Invalid credentials rejected, unauthenticated tenant request returns 401, cross-tenant request is denied, and Redis rate limiting returns 429 at its configured threshold. |

**Overall**: PASS — Phase 5 runtime flows and Phase 6 image build, vulnerability scan, and container checks passed. SonarQube analysis and GHCR publication remain dependent on external repository configuration.

## Environment and capability evidence

```text
docker: AVAILABLE — Docker Engine 29.10.1; Docker CLI at C:\Program Files\Docker\Docker\resources\bin\docker.exe.
node: AVAILABLE — v25.0.0.
playwright: AVAILABLE — Chromium installed with `npx playwright install chromium` (exit code 0).
infra-tier: PRIMARY(Docker-based PostgreSQL/Redis) — Testcontainers and disposable runtime containers used.
browser-tier: PRIMARY(Playwright) — Chromium ran all 3 E2E flows.
mail: AVAILABLE — Mailpit started locally; aggregate health endpoint returned 200.
```

Mailpit was pulled and launched using a temporary, empty Docker client configuration after the machine's default Docker credential-helper executable was found missing from PATH. The temporary configuration and test containers were removed/stopped after validation. The pre-existing local Compose PostgreSQL and Redis containers were left untouched.

## Test evidence

- Backend: `backend\mvnw.cmd clean test` with `DOCKER_HOST=npipe:////./pipe/dockerDesktopLinuxEngine`
  - Exit code: `0`; 9 tests, 9 passed, 0 failures, 0 errors, 0 skipped.
  - `EompBackendApplicationTests`: PostgreSQL/Redis-backed context, migrations, registration/login, password-reset email/token completion and one-time use, invitation acceptance and membership persistence, no-search asset listing, and Redis rate-limit threshold.
  - `JwtConfigurationTests`: 2 passed; `PasswordResetTokenEntityTests`: 1 passed; `WorkOrderStateMachineTests`: 1 passed.
- Frontend:
  - `npm test`: exit code `0`, 3 passed.
  - `npm run lint`: exit code `0`.
  - `npm run typecheck`: exit code `0`.
  - `npm run build`: exit code `0`.
  - `npm audit --audit-level=high`: exit code `0`, no vulnerabilities reported.
- Runtime:
  - Compose built and started frontend, backend, PostgreSQL, Redis, Mailpit, and MinIO-compatible Silo. Frontend/backend images ran as non-root; backend, frontend, PostgreSQL, Redis, Mailpit health checks and Silo's HTTP readiness probe passed. Host ports were bound to loopback.
- Playwright: `npm run test:e2e`
  - Exit code: `0`; 4 passed, 0 failed.
  - `auth.spec.ts`: rejects an invalid password, then signs in and opens the correct organization dashboard.
  - `accessibility.spec.ts`: axe checks found no WCAG 2.2 A/AA violations on login and the organization dashboard.
  - `maintenance.spec.ts`: verifies unauthenticated access is rejected, creates a request in the UI, then reloads and confirms it persisted.
  - `tenant-security.spec.ts`: creates and reads back a protected request, verifies missing credentials return 401, and confirms another tenant cannot read it.

## Fixes made from runtime evidence

| Finding | Resolution |
|---|---|
| Organization registration wrote an audit row before Hibernate flushed the newly created organization and membership, violating `audit_logs_organization_id_fkey`. | Flush the saved membership before recording the audit event; PostgreSQL integration now verifies registration and membership persistence. |
| Invitation acceptance recorded its audit event before the invited membership was flushed, violating the audit actor foreign key. | Flush the new/reactivated membership before recording the invitation audit event; the invitation integration test verifies membership and one-time token behavior. |
| An omitted asset search query was passed as SQL NULL in a JPQL `lower(... like ...)` expression; PostgreSQL inferred `bytea` and returned `lower(bytea) does not exist`. | Normalize absent/blank search text to an empty string; the no-search asset listing is now covered by the integration test and dashboard E2E. |
| Playwright's password label also matched the password-visibility button, and the Next route-announcer added a second `role=alert`. | Use a specific password input locator and assert the exact visible error text. |
| Axe found low-contrast labels and helper text on login and the dashboard. | Darkened affected text colors and added automated WCAG 2.2 A/AA checks for those pages. |
| Aggregate health was 503 without SMTP. | Start local Mailpit for validation; `/actuator/health` is now 200. |
| Trivy found HIGH `CVE-2026-136270` in the backend image's glibc packages. | Install the current `libc6`, `libc-bin`, and `locales` packages in the runtime image; the rebuilt image uses the patched `2.35-0ubuntu3.19` packages and scans clean. |
| Trivy found HIGH/CRITICAL vulnerabilities in npm bundled with the frontend's Node base image; npm is not needed to run the standalone Next.js server. | Remove npm/npx from the final runtime image; the rebuilt non-root frontend passes its health check and all 4 E2E flows. |

The earlier registration 401 did not persist after a clean backend rebuild/restart; no broadening of the public security matchers was needed.

## Remaining coverage boundaries

SMTP delivery to an external provider and performance/load testing were not exercised. Password-reset and invitation token workflows were tested with a capturing test email sender; accessibility automation currently covers login and the dashboard, not every screen. SonarQube and GHCR publication require repository/registry configuration and were not invoked locally. These are explicit coverage/configuration boundaries, not failures of the verified flows. Next.js development mode emitted non-blocking instant-navigation validation warnings for dynamic dashboard/maintenance segments; production build and container E2E assertions passed.

## Verdict

```text
environment:
  docker: AVAILABLE — Docker Engine 29.10.1; PostgreSQL, Redis and Mailpit started
  node: AVAILABLE — v25.0.0
  playwright: AVAILABLE — Chromium installed; `npx playwright install chromium` exit_code: 0
  infra-tier: PRIMARY(Docker-based) — PostgreSQL Testcontainers and disposable runtime dependencies
  browser-tier: PRIMARY(Playwright) — Chromium; 4 browser/API flows with axe checks
startup: PASS — Docker Compose backend/frontend healthy; PostgreSQL, Redis, and Mailpit healthy; Silo readiness returned HTTP 200
integration: PASS — exit_code: 0, passed: 9, failed: 0, skipped: 0; PostgreSQL/Redis integration plus unit tests
e2e: PASS — exit_code: 0, passed: 4, failed: 0; auth, accessibility, maintenance persistence, and tenant isolation
image_scan: PASS — Trivy reported 0 HIGH/CRITICAL findings for the backend and frontend images
overall: PASS — Phase 5 deliverables and Phase 6 container build, runtime, E2E, and image-scan checks passed; external SonarQube/GHCR checks remain unverified
```
