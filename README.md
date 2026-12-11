# OpsCore

## Enterprise Operations Management Platform

- [Panduan pengembangan lokal](docs/development-setup.md)
- [PRD EOMP — Phase 0](docs/PRD.md)
- [Arsitektur — Phase 1](docs/architecture.md)
- [Desain database](docs/database-design.md)
- [Spesifikasi API](docs/api-documentation.md)
- [Model keamanan](docs/security.md)
- [Architecture Decision Records](docs/technical-decisions/)

## Struktur repository

- `frontend/` — Next.js App Router, React, TypeScript, dan Tailwind CSS.
- `backend/` — Spring Boot modular monolith dan migrasi Flyway.
- `compose.yaml` — aplikasi frontend/backend serta PostgreSQL, Redis, MinIO, dan Mailpit untuk penggunaan lokal.
- `docs/` — requirement, rancangan, dan panduan.

Lihat [panduan pengembangan lokal](docs/development-setup.md) untuk menjalankan seluruh stack dengan Docker Compose, pemeriksaan, dan konfigurasi CI/CD.