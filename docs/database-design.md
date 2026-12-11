# Desain Database EOMP

## Status

Rancangan konseptual Phase 1. DDL, tipe final, strategi partisi, dan migrasi belum dibuat. Tabel mengikuti prinsip tenant isolation dan transaksi relasional PostgreSQL.

## Diagram ERD konseptual

```mermaid
erDiagram
    ORGANIZATIONS ||--o{ ORGANIZATION_MEMBERS : has
    USERS ||--o{ ORGANIZATION_MEMBERS : joins
    ROLES ||--o{ ORGANIZATION_MEMBERS : grants
    ROLES ||--o{ PLATFORM_ROLE_ASSIGNMENTS : grants
    USERS ||--o{ PLATFORM_ROLE_ASSIGNMENTS : receives
    ROLES ||--o{ ROLE_PERMISSIONS : contains
    PERMISSIONS ||--o{ ROLE_PERMISSIONS : assigned
    ORGANIZATIONS ||--o{ INVITATIONS : issues
    ORGANIZATIONS ||--o{ ASSETS : owns
    ORGANIZATIONS ||--o{ ASSET_CATEGORIES : defines
    ORGANIZATIONS ||--o{ LOCATIONS : defines
    ASSET_CATEGORIES ||--o{ ASSETS : categorizes
    LOCATIONS ||--o{ ASSETS : locates
    USERS ||--o{ MAINTENANCE_REQUESTS : reports
    ORGANIZATIONS ||--o{ MAINTENANCE_REQUESTS : owns
    ASSETS o|--o{ MAINTENANCE_REQUESTS : concerns
    LOCATIONS o|--o{ MAINTENANCE_REQUESTS : occurs_at
    MAINTENANCE_REQUESTS ||--o{ MAINTENANCE_COMMENTS : has
    MAINTENANCE_REQUESTS ||--o{ MAINTENANCE_REQUEST_HISTORY : tracks
    ORGANIZATIONS ||--o{ WORK_ORDERS : owns
    MAINTENANCE_REQUESTS ||--o| WORK_ORDERS : creates
    WORK_ORDERS ||--o{ WORK_ORDER_ASSIGNMENTS : assigns
    ORGANIZATION_MEMBERS ||--o{ WORK_ORDER_ASSIGNMENTS : receives
    WORK_ORDERS ||--o{ WORK_ORDER_CHECKLIST_ITEMS : contains
    WORK_ORDERS ||--o{ WORK_ORDER_HISTORY : tracks
    ORGANIZATIONS ||--o{ TECHNICIAN_PROFILES : has
    ORGANIZATION_MEMBERS ||--o| TECHNICIAN_PROFILES : extends
    TECHNICIAN_PROFILES ||--o{ TECHNICIAN_SKILLS : has
    ORGANIZATIONS ||--o{ SKILLS : defines
    SKILLS ||--o{ TECHNICIAN_SKILLS : categorizes
    ORGANIZATIONS ||--o{ STORED_FILES : owns
    STORED_FILES ||--o{ MAINTENANCE_ATTACHMENTS : referenced_by
    MAINTENANCE_REQUESTS ||--o{ MAINTENANCE_ATTACHMENTS : includes
    STORED_FILES ||--o{ WORK_ORDER_EVIDENCE : referenced_by
    WORK_ORDERS ||--o{ WORK_ORDER_EVIDENCE : includes
    USERS ||--o{ NOTIFICATIONS : receives
    ORGANIZATIONS ||--o{ NOTIFICATIONS : scopes
    ORGANIZATIONS ||--o{ AUDIT_LOGS : scopes
    USERS o|--o{ AUDIT_LOGS : acts
    USERS ||--o{ REFRESH_TOKENS : owns
    ORGANIZATIONS ||--o{ OUTBOX_EVENTS : scopes
```

Relasi pada diagram menunjukkan bentuk konseptual; kolom audit actor, tenant dan komposit FK harus diterapkan konsisten di DDL. Entity yang bersifat platform-global (mis. `users`, `roles`, `permissions`, `refresh_tokens`) tidak diberi `organization_id` kecuali data tersebut benar-benar tenant-specific.

## Entitas dan invariants

| Tabel | Kolom penting dan aturan |
| --- | --- |
| `organizations` | UUID PK, `name`, `slug` unik, `status`, `created_at`, `updated_at`; soft-disable tenant, bukan hard-delete normal. |
| `users` | UUID PK, normalized unique email, `password_hash`, `status`, timestamps. User global dapat memiliki beberapa membership. |
| `roles` | UUID PK, `scope` (`PLATFORM`/`ORGANIZATION`), `code`, label; unique `(scope, code)`. Role bawaan dikelola seed/migrasi, bukan input bebas. |
| `permissions` | UUID PK, unique `code`, deskripsi. |
| `role_permissions` | PK/unique `(role_id, permission_id)`; hanya role dan permission scope yang kompatibel. |
| `organization_members` | UUID PK, `organization_id`, `user_id`, `role_id`, `status`, `joined_at`; unique `(organization_id,user_id)`; FK tenant ke organisasi; role harus scope organization. |
| `platform_role_assignments` | PK `(user_id, role_id)` untuk role scope platform; khusus akses platform, tidak dipakai untuk operasi tenant biasa. |
| `invitations` | UUID, tenant, email normalized, role, token hash, expiry, accepted/revoked timestamps; satu token hanya dapat dipakai sekali. |
| `asset_categories` | Tenant, nama, status; unique `(organization_id, normalized_name)`. |
| `locations` | Tenant, nama/kode dan opsional parent location; parent harus berada pada tenant yang sama. |
| `assets` | Tenant, category/location, asset tag, name, status, condition, purchase/warranty dates; unique `(organization_id, asset_tag)`; archive timestamps. |
| `maintenance_requests` | Tenant, reporter, optional asset/location, title/description, priority, category, status, rejection/resolution notes, submitted/updated timestamps, `version`; reporter dan referensi tenant harus cocok. |
| `maintenance_comments` | Tenant, request, author, body, timestamps; tenant/request/author references konsisten; edit policy ditetapkan saat implementasi. |
| `maintenance_request_history` | Tenant, request, from/to status, actor, reason, timestamp; append-only untuk histori state. |
| `work_orders` | Tenant, request, description, priority, status, due date, completion notes, verifier, `version`; MVP membatasi satu work order utama per request dengan unique `(organization_id, request_id)`. |
| `work_order_assignments` | Tenant, work order, organization member teknisi, assigner, assigned/unassigned time; assignment hanya untuk membership aktif dengan role yang diizinkan. |
| `work_order_checklist_items` | Tenant, work order, label, order, required flag, completion state, completed by/at. |
| `work_order_history` | Tenant, work order, from/to status, actor, reason, timestamp; append-only. |
| `technician_profiles` | Tenant, member, availability state, profile fields; unique `(organization_id, member_id)`. |
| `skills` / `technician_skills` | Skill tenant-scoped; unique membership-skill pair; mendukung filtering assignment. |
| `stored_files` | Tenant, uploader, opaque object key, original filename as metadata, media type, byte size, checksum, scan state, created time. Object key tidak berasal dari input path user. |
| `maintenance_attachments` / `work_order_evidence` / `asset_documents` | Relasi eksplisit antara file dan domain entity; semua FK tenant-scoped. Hindari FK polimorfik tanpa integritas referensial. |
| `notifications` | Tenant, recipient user, event/type, safe display data, optional target type/id, read/delivered timestamps. Target divalidasi ulang saat dibuka. |
| `audit_logs` | Tenant nullable hanya untuk event platform; actor nullable untuk aksi sistem; action, entity type/id, safe metadata JSON, timestamp, correlation ID. Append-only. |
| `refresh_tokens` | User, token hash, family/session ID, expiry, rotated/revoked timestamps, reuse marker; token plaintext tidak disimpan. |
| `password_reset_tokens` | User, token hash, expiry, consumed timestamp; satu kali pakai. |
| `outbox_events` | Tenant nullable untuk event platform, event type, aggregate ID, payload allowlisted, created/available/processed time, attempts, last error code. Tanpa secret/credential di payload. |

## Aturan tenant dan constraint

1. Setiap tabel yang memuat data organisasi menyimpan `organization_id NOT NULL`.
2. Tabel tenant menyediakan unique key `(organization_id, id)` agar referensi child dapat memakai composite FK `(organization_id, parent_id)`. Ini mencegah relasi lintas organisasi di tingkat database.
3. Relasi ke user global tetap memvalidasi membership di service. Untuk data yang membutuhkan anggota tenant (mis. assignment), gunakan FK ke `(organization_id, user_id)` pada `organization_members`.
4. `organization_members` unique per pasangan organisasi/user; membership nonaktif tidak otomatis menghapus histori bisnis.
5. Gunakan `timestamptz` dan simpan waktu dalam UTC; konversi zona waktu untuk presentasi dan definisi laporan.
6. Gunakan optimistic locking (`version`) pada request/work order untuk mencegah update bersamaan menimpa perubahan.
7. Status/pilihan terbatas memakai enum aplikasi atau CHECK constraint; perubahan state tetap divalidasi oleh domain service.
8. Jangan cascade hard delete pada data historis. Gunakan archive/disable untuk organisasi, aset, dan user bila diperlukan; retensi penghapusan harus diputuskan.
9. Flyway menjadi satu-satunya mekanisme perubahan skema di lingkungan bersama.
10. App runtime DB role tidak memperoleh `UPDATE`/`DELETE` pada `audit_logs`; migration role terpisah. Hak minimal ini perlu diverifikasi pada konfigurasi database aktual.

## Indeks awal

- Unique: `users(lower(email))`; `organizations(slug)`; `organization_members(organization_id,user_id)`; `assets(organization_id,asset_tag)`; `work_orders(organization_id,request_id)`; kode role/permission.
- Listing: `(organization_id,status,updated_at DESC)` untuk maintenance requests dan work orders.
- Asset browse: `(organization_id,status,category_id)` dan index pencarian yang dipilih setelah query nyata diukur.
- Assignments: `(organization_id,member_id,assigned_at)` untuk query beban kerja; `(organization_id,work_order_id)`.
- Audit: `(organization_id,created_at DESC)` dan `(organization_id,entity_type,entity_id,created_at DESC)`.
- Notifications: `(recipient_user_id,read_at,created_at DESC)`; validasi tenant sebelum return.
- Outbox: `(processed_at,available_at,created_at)` untuk worker.
- FK dan timestamp query perlu index sesuai rencana PostgreSQL; hindari menambah indeks tanpa workload/query yang relevan.

Indeks final, pencarian teks, dan rencana `EXPLAIN ANALYZE` ditetapkan saat endpoint dan dataset tersedia. Jangan mengklaim kinerja dari desain indeks saja.

## Retensi, soft delete, dan file

- Audit, status history, dan work order selesai tidak dihapus melalui UI.
- Aset dapat diarsipkan; organization/user dapat dinonaktifkan tanpa menghapus referensi historis.
- Kebijakan retensi/hard-delete untuk akun, file, reset token, refresh token, outbox, dan audit harus disetujui sebelum data nyata digunakan.
- File disimpan privat di object storage; database menyimpan metadata. Upload/download melalui API atau URL sementara setelah otorisasi; ukuran/jenis/scan state diperiksa.
