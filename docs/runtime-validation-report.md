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
| GitHub Actions CI and Trivy | PASS | 0 | GitHub-hosted run [#48836804574](https://github.com/DRoDREW/OpsCore/actions/runs/48836804574) for the current `main` commit (`e7de9b25aa7a05747ddc0efe0d8f11c867f2d43f`) completed successfully. Backend/frontend checks, E2E, source/config scan, image builds, and both image scans passed. |
| GitHub Actions release verification | PASS | 0 | Release run [#48987666154](https://github.com/DRoDREW/OpsCore/actions/runs/48987666154) passed backend/frontend tests and E2E for tag `OpsCore` at the current commit. |
| GHCR release build and publication | FAIL | 1 | The release run failed while building the backend image: the Docker build invoked Maven Wrapper, which attempted to download Maven and failed. Image scans, registry login, and publication were skipped. `backend/Dockerfile` now uses Maven already installed in the builder image; local backend packaging passed, but the Docker daemon was unavailable for a local image-build check. |
| GitHub Actions SonarQube step | SKIPPED | — | The CI run skipped analysis and executed the configured notice step. Repository Actions settings currently have no variables or secrets; `SONAR_HOST_URL` and `SONAR_TOKEN` are still required. |

**Overall**: PARTIAL — Phase 5 runtime flows, CI, Trivy, and release verification passed. The GHCR build failure has a local Dockerfile fix but still needs a GitHub run; SonarQube remains blocked on repository Actions configuration.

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

SMTP delivery to an external provider and performance/load testing were not exercised. Password-reset and invitation token workflows were tested with a capturing test email sender; accessibility automation currently covers login and the dashboard, not every screen. GitHub-hosted CI and release verification passed, but the release image build failed before scanning or publication. The backend Dockerfile has been corrected locally; it needs to be pushed and verified by a new GitHub run. The local Docker daemon was unavailable, so no local image rebuild was possible. SonarQube remains skipped because the repository Actions variable and secret are absent. These are explicit coverage/configuration boundaries, not failures of the verified flows. Next.js development mode emitted non-blocking instant-navigation validation warnings for dynamic dashboard/maintenance segments; production build and container E2E assertions passed.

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
image_scan: PASS — Trivy reported 0 HIGH/CRITICAL findings locally and both GitHub Actions image scans passed
github_actions: PASS — CI run 48836804574 completed successfully for current HEAD; SonarQube step skipped because repository configuration is absent
release_verify: PASS — release run 48987666154 passed test and E2E verification for tag OpsCore
ghcr: FAIL — publish job 150675566928 failed in backend image build; Dockerfile fix is local and awaits GitHub validation
sonarqube: SKIPPED — repository Actions variable SONAR_HOST_URL and secret SONAR_TOKEN are not configured
overall: PARTIAL — CI/Trivy and release verification passed; GHCR fix awaits a GitHub rerun and SonarQube awaits repository configuration
```
