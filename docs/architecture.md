# Arsitektur Sistem EOMP

## Status dan ruang lingkup

- Fase: 1 — System Architecture
- Status: Baseline disetujui untuk memulai Phase 2; keputusan terbuka tetap perlu ditinjau sebelum fitur terkait.
- Dasar: [PRD](PRD.md); keputusan rinci tercatat di [ADRs](technical-decisions/).
- Ini adalah rancangan, bukan bukti bahwa aplikasi atau infrastrukturnya telah dibangun atau diuji.

## Prinsip arsitektur

1. Mulai sebagai modular monolith; tidak ada komunikasi antar-microservice.
2. PostgreSQL menjadi sumber kebenaran untuk transaksi domain.
3. Otorisasi tenant dan aturan workflow diperiksa backend.
4. Domain berkomunikasi melalui kontrak modul; hindari akses langsung ke repository modul lain.
5. Integrasi eksternal dan cache tidak boleh menjadi prasyarat kebenaran bisnis.
6. Pilihan implementasi yang belum divalidasi ditandai sebagai keputusan Phase 2.

## Diagram konteks dan runtime

Browser menggunakan satu origin. Reverse proxy/Ingress meneruskan `/api/v1/**` ke Spring Boot dan route aplikasi ke Next.js. Cookie refresh tetap host-only; frontend tidak menyimpan refresh token yang dapat dibaca JavaScript.

```mermaid
flowchart LR
    U[Pengguna] --> B[Browser]
    B -->|halaman dan asset| WEB[Next.js App Router]
    B -->|/api/v1/** same-origin| API[Spring Boot REST API]
    API --> IAM[Identity and Access]
    API --> DOM[Domain modules]
    IAM --> PG[(PostgreSQL)]
    DOM --> PG
    DOM --> REDIS[(Redis: throttling)]
    DOM --> OBJ[(Private S3-compatible object storage)]
    PG --> OUTBOX[Transactional outbox]
    OUTBOX --> NOTIF[In-app notification worker]
    NOTIF --> PG
    API --> OBS[Actuator and Micrometer]
    OBS --> PROM[Prometheus]
    PROM --> GRAF[Grafana]
```

### Routing dan trust boundaries

- Browser → API: same-origin HTTPS; akses API menggunakan bearer access token. Pada deployment, Ingress merutekan API ke backend.
- Browser → Next.js: menyajikan UI. Next.js tidak menjadi otoritas authorization; semua keputusan izin tetap dilakukan backend.
- API → PostgreSQL: jaringan privat, user runtime dengan hak minimum.
- API → Redis: untuk throttling terdistribusi yang terbatas; kegagalan Redis harus ditangani eksplisit dan kebijakan fail-open/fail-closed ditentukan khusus per endpoint.
- API → object storage: bucket privat; akses file selalu melewati pemeriksaan tenant dan izin.
- Prometheus mengakses endpoint metrik internal; endpoint manajemen tidak diekspos sebagai API publik.

## Backend modular monolith

Usulan package-by-feature:

```text
com.opscore.eomp
├── shared
│   ├── api          # problem response, pagination, correlation ID
│   ├── security     # principal, tenant context, authorization helpers
│   └── persistence  # base auditing/configuration; bukan domain repository umum
├── identity         # authentication, refresh sessions, password recovery
├── organizations    # organizations, memberships, invitations, organization roles
├── assets           # assets, categories, locations, documents
├── maintenance      # requests, comments, attachments, request history
├── workorders       # assignments, checklist, evidence, transitions, history
├── workforce        # technician profile, skills, availability
├── notifications    # inbox, delivery from outbox
├── audit            # append-only audit records and queries
└── reporting        # dashboard metrics and CSV exports
```

Aturan dependency:

- Controller hanya mengubah/menampilkan DTO; entity JPA tidak keluar dari modul.
- Use case/service menjadi batas transaksi dan memanggil domain pemilik data.
- Modul tidak mengambil alih repository atau tabel modul lain. Baca lintas domain memakai query/projection khusus yang disepakati.
- `shared` hanya berisi concern lintas domain yang stabil, bukan tempat menaruh business logic.
- Operasi yang mengubah status menggunakan satu use case yang memeriksa izin, tenant, transisi, optimistic version, dan audit event dalam transaksi.
- Migrasi Flyway menjadi satu urutan skema; setiap migrasi tetap ditinjau dengan pemilik tabel dan dampak kompatibilitasnya.

### Event dan notifikasi

Perubahan penting dan audit dicatat dalam transaksi domain. Untuk notifikasi yang tidak harus selesai sebelum respons API, transaksi juga memasukkan event ke outbox PostgreSQL. Worker di aplikasi memproses outbox dan membuat notifikasi inbox, dengan retry/backoff dan pencatatan kegagalan. Outbox mencegah kehilangan event antara commit domain dan pemrosesan notifikasi tanpa menambahkan broker pada MVP. Mekanisme locking, retry, dan idempotensi dirinci saat implementasi.

## Struktur frontend yang diusulkan

```text
frontend/
├── app/
│   ├── (public)/login/
│   ├── (public)/forgot-password/
│   ├── (app)/dashboard/
│   ├── (app)/organizations/[organizationId]/
│   │   ├── assets/
│   │   ├── maintenance-requests/
│   │   ├── work-orders/
│   │   ├── technicians/
│   │   ├── team/
│   │   ├── notifications/
│   │   ├── reports/
│   │   ├── audit-logs/
│   │   └── settings/
│   └── api/                 # hanya jika Next.js BFF/rewrite diperlukan
├── components/
│   ├── layout/
│   ├── data-table/
│   ├── forms/
│   ├── feedback/            # loading, error, empty
│   └── ui/
├── features/
│   ├── auth/
│   ├── assets/
│   ├── maintenance/
│   ├── work-orders/
│   └── organizations/
├── lib/
│   ├── api-client/
│   ├── auth/
│   ├── schemas/
│   └── formatters/
└── tests/
```

Struktur route dan framework dapat disesuaikan saat inisialisasi; jangan membuat folder kosong untuk semua fitur sebelum ada kebutuhan implementasi. TanStack Query mengelola server state, React Hook Form + Zod mengelola form/validasi, dan komponen bersama tidak memiliki aturan bisnis tenant.

## Alur utama

1. Pengguna login; backend menerbitkan access token berumur singkat dan refresh token opaque dalam cookie HttpOnly.
2. Pengguna memilih organisasi dari daftar keanggotaannya. ID organisasi di route adalah input yang tidak tepercaya sampai diverifikasi.
3. Setiap request tenant menyebut organisasi di path dan melewati autentikasi, pemeriksaan membership/role/izin, lalu query tenant-scoped.
4. Use case memvalidasi aturan domain, menyimpan perubahan dan audit event secara transaksional.
5. Event notifikasi ditulis ke outbox dan diproses menjadi notifikasi in-app.
6. Dashboard/report mengambil agregat backend yang menghormati scope tenant dan izin.

## Keputusan deployment dan operasional

- Dev lokal: PostgreSQL, Redis, dan MinIO lewat Docker Compose; frontend dan backend berjalan di host sampai Dockerfiles masuk pada Phase 6. Konfigurasi/secrets lokal melalui environment yang tidak dicommit.
- CI membangun dan menguji frontend/backend secara terpisah, lalu menghasilkan image.
- Kubernetes, Helm, ArgoCD, Prometheus, dan Grafana adalah fase lanjutan, bukan syarat menyelesaikan alur MVP lokal.
- Belum dipilih cloud provider atau batas ketersediaan produksi.

## Keputusan yang perlu ditinjau sebelum Phase 3 atau deployment

- Apakah browser/API dapat dijaga same-origin pada target deployment.
- Parameter expiry, rotasi dan cookie auth yang final.
- Apakah kebijakan lintas tenant cukup dengan guard aplikasi + constraint database untuk MVP, atau membutuhkan PostgreSQL RLS.
- Batas ukuran dan jenis file, masa retensi, serta strategi malware scanning.
- Definisi metrik operasional dan kalender/zona waktu.
- Kebijakan retry dan observabilitas untuk outbox.
