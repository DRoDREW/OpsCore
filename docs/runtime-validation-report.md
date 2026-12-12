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
| GitHub Actions CI and Trivy | PASS | 0 | GitHub-hosted run [#48989078035](https://github.com/DRoDREW/OpsCore/actions/runs/48989078035) passed for commit `90ab1cb12f8970b0a2444ae851cca3788fb9a347`: backend/frontend checks, E2E, source/config scan, image builds, and both image scans. |
| GitHub Actions release verification | PASS | 0 | Release run [#48989918301](https://github.com/DRoDREW/OpsCore/actions/runs/48989918301) passed backend/frontend tests and E2E for release `v0.1.1`. |
| GHCR release build, scans, and publication | PASS | 0 | The release run built and scanned both images, then published immutable `sha-90ab1cb12f8970b0a2444ae851cca3788fb9a347` tags. Both packages are public: [backend](https://github.com/DRoDREW/OpsCore/pkgs/container/opscore-backend) and [frontend](https://github.com/DRoDREW/OpsCore/pkgs/container/opscore-frontend). |
| GitHub Actions SonarQube step | FAILED | — | CI run [#48994646927](https://github.com/DRoDREW/OpsCore/actions/runs/48994646927) successfully uploaded analysis using the configured host and secret, but the Quality Gate failed: one new Java reliability issue and 0% coverage against the 80% new-code threshold. The first CI-based analysis treated 1,211 coverable lines as new; the regex finding is being fixed, while the initial coverage baseline needs resolution. |

**Overall**: PARTIAL — Phase 6 CI, Trivy, release verification, and GHCR publication are externally verified. SonarCloud CI-based analysis is configured and uploaded successfully, but its Quality Gate is red due to the initial new-code coverage baseline and a reliability issue.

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
| The initial release run failed in the backend image build because the Maven Wrapper bootstrap failed inside the builder container. | Use the Maven executable already installed in the builder image. Commit `90ab1cb` passed CI image builds/scans, and release `v0.1.1` passed verify, image scans, and GHCR publication. |

The earlier registration 401 did not persist after a clean backend rebuild/restart; no broadening of the public security matchers was needed.

## Remaining coverage boundaries

SMTP delivery to an external provider and performance/load testing were not exercised. Password-reset and invitation token workflows were tested with a capturing test email sender; accessibility automation currently covers login and the dashboard, not every screen. The local Docker daemon was unavailable during follow-up, but GitHub-hosted CI/CD successfully built and scanned the images. SonarCloud now uploads through CI; its first effective analysis marked 1,211 lines as new and has no uploaded coverage, so the 80% new-code coverage gate fails until the existing code is established as the baseline or coverage is added. The Sonar scanner failure also prevented E2E steps from running in that latest CI attempt. These are explicit validation boundaries, not failures of the verified flows. Next.js development mode emitted non-blocking instant-navigation validation warnings for dynamic dashboard/maintenance segments; production build and container E2E assertions passed in the prior successful CI run.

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
image_scan: PASS — Trivy reported 0 HIGH/CRITICAL findings locally and CI/release image scans passed
github_actions: PARTIAL — prior CI run 48989078035 passed; latest CI run 48994646927 passed backend/frontend checks but failed at SonarQube Quality Gate, so subsequent E2E/build-and-scan jobs were skipped
release_verify: PASS — release run 48989918301 passed test and E2E verification for v0.1.1
ghcr: PASS — backend and frontend images are public with immutable sha-90ab1cb12f8970b0a2444ae851cca3788fb9a347 tags
sonarqube: FAILED — analysis upload succeeded; Quality Gate failed on one new reliability issue and 0% new-code coverage (80% required across 1,211 new coverable lines)
overall: PARTIAL — Phase 6 CI/CD, Trivy, and GHCR are verified; SonarQube awaits repository configuration
```
