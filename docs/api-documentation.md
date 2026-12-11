# Spesifikasi API EOMP

## Status dan konvensi

Kontrak ini berawal dari rancangan Phase 1. Endpoint auth dasar, password reset, undangan, anggota, aset, permintaan maintenance, komentar, dan work order inti tersedia pada backend Phase 3. UI frontend untuk menerima undangan/reset dan alur tenant inti tersedia pada Phase 4. Dashboard agregat dan endpoint reporting/export di tabel ini masih berupa rancangan; UI laporan Phase 4 menyusun tampilan dan ekspor CSV terbatas dari list endpoint yang tersedia. Semua endpoint memakai prefix `/api/v1`, JSON kecuali unggah/unduh file, DTO eksplisit, dan validasi server-side.

- Tenant route berbentuk `/organizations/{organizationId}/...`; ID path tidak membuktikan hak akses.
- Authenticated API memakai bearer access token. Refresh endpoint menggunakan cookie HttpOnly dan CSRF/origin protection seperti dijelaskan dalam [security model](security.md).
- Timestamp ISO 8601 UTC. UUID textual. Enum dikirim sebagai string uppercase.
- List response memakai page/size/sort; `size` default 20, maksimum 100. Sort field harus allowlist.
- `Idempotency-Key` disarankan untuk retry operasi create yang berisiko duplikat; tepatnya ditentukan saat implementasi.
- Tidak ada endpoint tenantless untuk membaca data operasional.

## Auth dan identitas

| Method | Path | Tujuan | Akses |
| --- | --- | --- | --- |
| POST | `/auth/login` | Validasi kredensial; mengembalikan access token dan menetapkan refresh cookie. | Publik, rate-limited |
| POST | `/auth/password/forgot` | Mengirim instruksi reset secara generik agar keberadaan akun tidak terungkap. | Publik, rate-limited |
| POST | `/auth/password/reset` | Memakai token reset sekali dan mencabut sesi refresh lama. | Token reset |
| POST | `/auth/refresh` | Rotasi refresh token; menerbitkan access token baru. | Refresh cookie + CSRF |
| POST | `/auth/logout` | Mencabut refresh token/session dan menghapus cookie. | Authenticated |
| POST | `/auth/invitations/accept` | Menerima undangan yang valid dan menyiapkan akun/membership. | Token undangan |
| GET | `/me` | Profil pengguna aktif. | Authenticated |
| GET | `/me/organizations` | Daftar organisasi yang boleh dipilih pengguna. | Authenticated |

## Tenant resources

| Method | Path | Tujuan | Izin konseptual |
| --- | --- | --- | --- |
| GET/PATCH | `/organizations/{organizationId}` | Baca/perbarui profil organisasi. | Member; update Org Admin |
| GET | `/organizations/{organizationId}/members` | Daftar anggota dengan pagination. | Read authorized |
| PATCH | `/organizations/{organizationId}/members/{memberId}/role` | Ubah role membership. | Org Admin |
| POST | `/organizations/{organizationId}/members/{memberId}/deactivate` | Nonaktifkan membership tanpa menghapus histori. | Org Admin |
| POST | `/organizations/{organizationId}/invitations` | Buat undangan; pembuatan mengirim link via email. | Org Admin |
| POST | `/organizations/{organizationId}/invitations/{invitationId}/revoke` | Cabut undangan. | Org Admin |
| GET/POST | `/organizations/{organizationId}/assets` | Daftar/buat aset. | Read member role; create manager/admin |
| GET/PATCH | `/organizations/{organizationId}/assets/{assetId}` | Detail/perubahan aset. | Tenant read; update authorized |
| POST | `/organizations/{organizationId}/assets/{assetId}/archive` | Arsipkan aset tanpa menghapus histori. | Org Admin/Operations Manager |
| GET/POST | `/organizations/{organizationId}/asset-categories` | Daftar/buat kategori aset. | Read authorized; manage Org Admin |
| GET/POST | `/organizations/{organizationId}/locations` | Daftar/buat lokasi. | Read authorized; manage Org Admin |
| GET/POST | `/organizations/{organizationId}/maintenance-requests` | Daftar/buat permintaan. | List role-filtered; create active member except Auditor |
| GET/PATCH | `/organizations/{organizationId}/maintenance-requests/{requestId}` | Detail/perubahan field yang diizinkan. | Tenant and ownership/role policy |
| POST | `/organizations/{organizationId}/maintenance-requests/{requestId}/approve` | Setujui permintaan. | Operations Manager/Supervisor/Admin |
| POST | `/organizations/{organizationId}/maintenance-requests/{requestId}/reject` | Tolak dengan reason wajib. | Operations Manager/Supervisor/Admin |
| POST | `/organizations/{organizationId}/maintenance-requests/{requestId}/review` | Pindahkan permintaan SUBMITTED ke UNDER_REVIEW. | Operations Manager/Supervisor/Admin |
| POST | `/organizations/{organizationId}/maintenance-requests/{requestId}/comments` | Tambah komentar. | Member yang berhak atas permintaan |
| POST | `/organizations/{organizationId}/maintenance-requests/{requestId}/attachments` | Upload lampiran tervalidasi. | Member yang berhak |
| GET/POST | `/organizations/{organizationId}/work-orders` | Daftar/buat work order dari permintaan disetujui. | Read authorized; create manager/supervisor/admin |
| GET/PATCH | `/organizations/{organizationId}/work-orders/{workOrderId}` | Detail/perubahan field yang diizinkan. | Tenant and assignment/role policy |
| PUT | `/organizations/{organizationId}/work-orders/{workOrderId}/assignments` | Tetapkan teknisi/assignment. | Manager/Supervisor/Admin |
| POST | `/organizations/{organizationId}/work-orders/{workOrderId}/transitions` | Jalankan transisi domain yang valid. | Role/assignee and state policy |
| POST | `/organizations/{organizationId}/work-orders/{workOrderId}/evidence` | Upload bukti kerja. | Assignee/authorized supervisor |
| GET | `/organizations/{organizationId}/technicians` | Daftar profil dan workload teknisi. | Authorized organization members |
| GET/PATCH | `/organizations/{organizationId}/technicians/{memberId}` | Baca/perbarui profil teknisi. | Self-limited or manager/admin |
| GET/POST | `/organizations/{organizationId}/skills` | Daftar/buat spesialisasi teknisi tenant. | Read authorized; manage Org Admin |
| GET | `/organizations/{organizationId}/dashboard` | Metrik operasional aktual. | Manager/Supervisor/Admin; restricted view others |
| GET | `/organizations/{organizationId}/reports/{reportType}` | Data laporan paginated/filtered. | Manager/Admin/Auditor read-only |
| GET | `/organizations/{organizationId}/reports/{reportType}/export` | Ekspor CSV terbatas dan terotorisasi. | Manager/Admin/Auditor as permitted |
| GET | `/organizations/{organizationId}/notifications` | Inbox pengguna aktif. | Own notifications |
| POST | `/organizations/{organizationId}/notifications/{notificationId}/read` | Tandai notifikasi milik pengguna sebagai dibaca. | Own notification |
| GET | `/organizations/{organizationId}/audit-logs` | Cari audit event dengan filter/pagination. | Admin/Auditor; manager policy-limited |

Platform-level organization administration menggunakan namespace terpisah `/api/v1/platform/**`, hanya dengan platform role eksplisit dan audit. Tidak menggunakan endpoint tenant biasa untuk menghindari perluasan privilege diam-diam.

## Pola list dan filter

Contoh:

```text
GET /api/v1/organizations/{organizationId}/assets?page=0&size=20&sort=updatedAt,desc&status=ACTIVE&query=pump
```

Respons list:

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalItems": 0,
  "totalPages": 0
}
```

Filter harus allowlist dan scope organization diterapkan server-side sebelum sorting, pagination, atau aggregation. Batas maksimum ukuran harus dipaksakan backend. Endpoint ekspor mempunyai batas row/time dan tidak mengandalkan parameter klien untuk mengizinkan tenant.

## Perubahan workflow

- `POST .../maintenance-requests/{id}/approve` hanya berlaku pada status yang dapat ditinjau; response mengembalikan resource dan version baru.
- Sebelum approve/reject, request harus dipindahkan dari `SUBMITTED` ke `UNDER_REVIEW`; setiap aksi memakai `expectedVersion`.
- `POST .../reject` memerlukan `reason` non-blank.
- `POST .../work-orders/{id}/transitions` menerima target status, catatan/checklist yang diwajibkan, dan `expectedVersion`; state machine menentukan transisi yang legal dan hak aktornya.
- Assignment hanya menerima anggota aktif dengan role `TECHNICIAN` di organisasi yang sama; pencocokan skill belum termasuk Phase 3.
- Konflik versi/status mengembalikan `409 Conflict`; tidak ada partial update.
- Pembatalan work order menutup maintenance request terkait (`CLOSED`) dengan alasan, karena MVP mengizinkan satu work order per request.

Transisi awal yang diusulkan:

```mermaid
stateDiagram-v2
    [*] --> SUBMITTED
    SUBMITTED --> UNDER_REVIEW
    UNDER_REVIEW --> APPROVED
    UNDER_REVIEW --> REJECTED
    APPROVED --> IN_PROGRESS: work order mulai
    IN_PROGRESS --> RESOLVED: work order diverifikasi selesai
    RESOLVED --> CLOSED
    APPROVED --> CLOSED: work order dibatalkan
    IN_PROGRESS --> CLOSED: work order dibatalkan
```

```mermaid
stateDiagram-v2
    [*] --> OPEN
    OPEN --> ASSIGNED
    OPEN --> CANCELLED
    ASSIGNED --> IN_PROGRESS
    ASSIGNED --> CANCELLED
    IN_PROGRESS --> PENDING_VERIFICATION
    IN_PROGRESS --> CANCELLED
    PENDING_VERIFICATION --> COMPLETED: supervisor verifies
    PENDING_VERIFICATION --> IN_PROGRESS: supervisor returns with reason
```

`REJECTED`, `CLOSED`, `COMPLETED`, dan `CANCELLED` adalah terminal pada MVP. Setiap transisi menulis history dan audit event secara atomik. Pembatalan request/work order, penggantian work order yang dibatalkan, dan hak tepat tiap transisi masih perlu disetujui sebelum implementasi. Bila satu request perlu beberapa work order sepanjang siklus hidupnya, unique constraint konseptual di ERD harus diubah sebelum migrasi awal.

## Error response

Gunakan bentuk konsisten berbasis Problem Details:

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Status resource berubah; muat ulang sebelum mencoba lagi.",
  "instance": "/api/v1/organizations/{organizationId}/work-orders/{workOrderId}/transitions",
  "code": "WORK_ORDER_VERSION_CONFLICT",
  "traceId": "server-generated-correlation-id"
}
```

Validation error dapat menambahkan `errors: [{ "field": "title", "code": "NotBlank" }]`. Jangan mengirim stack trace, SQL, token, secret, atau data tenant lain. Status umum: `400` input tidak valid, `401` belum autentikasi, `403` terautentikasi tetapi dilarang, `404` resource tidak ada/di luar scope sesuai kebijakan anti-enumerasi, `409` konflik state/version, `413` upload terlalu besar, `415` tipe konten tidak diterima, `429` rate limit.

## Kontrak yang harus difinalkan saat implementasi

- Detail bentuk DTO, validasi field dan payload patch.
- Semantik status kode `403` vs `404` untuk resource lintas tenant agar konsisten dan tidak membocorkan keberadaan.
- Batas ekspor dan jenis report.
- Idempotency store/retention untuk operasi create.
- OpenAPI generator/versioning dan policy kompatibilitas.
