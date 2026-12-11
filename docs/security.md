# Model Keamanan EOMP

## Status

Security model ini dirancang pada Phase 1 dan sebagian kontrol identitas, RBAC tenant, token, serta workflow mulai diterapkan di Phase 3. Implementasi belum menyeluruh dan security assessment belum dilakukan; threat model ini tetap menjadi kriteria untuk fase berikutnya.

## Prinsip

- Deny-by-default dan least privilege.
- Backend adalah otoritas autentikasi, role, tenant, ownership, assignment, dan workflow.
- ID dari URL/body/header adalah input tidak tepercaya.
- Tidak menaruh credential, token, atau data sensitif dalam log, telemetry, atau URL.
- Perubahan kritis dicatat; audit log dapat dibaca dengan izin khusus dan tidak dapat diubah melalui API operasional.

## Model identitas dan sesi

1. User global dapat memiliki membership per organisasi; role tenant melekat pada membership.
2. Super Administrator merupakan platform privilege yang terpisah dari role tenant, tersedia hanya melalui platform endpoint dan semua tindakan lintas tenant harus diaudit.
3. Password disimpan sebagai hash adaptif BCrypt melalui Spring Security; parameter kerja ditetapkan dan ditinjau pada implementasi.
4. Login menerbitkan access token JWT berumur singkat (target awal 5–10 menit) dan refresh token opaque acak.
5. Browser menyimpan access token hanya dalam memori aplikasi; refresh token disimpan dalam cookie `HttpOnly`, `Secure` di HTTPS, `SameSite=Lax`, host-only dan path terbatas ke auth endpoint. Jangan simpan refresh token di localStorage/sessionStorage.
6. API menggunakan HTTPS dan same-origin route pada deployment. Untuk refresh/logout berbasis cookie, validasi `Origin` dan proteksi CSRF eksplisit; konfigurasi CORS tidak menggunakan wildcard dengan credentials.
7. Database hanya menyimpan hash refresh token. Rotasi bersifat satu-kali; reuse token yang sudah dirotasi mencabut keluarga sesi dan menghasilkan security event.
8. Logout, reset password, perubahan status user, dan tindakan admin dapat mencabut sesi/token terkait.
9. Token reset/undangan juga opaque, tersimpan hash, memiliki expiry dan hanya dapat digunakan sekali. Reset request tidak mengungkap apakah email terdaftar.
10. JWT memuat subject dan claim minimum (issuer, audience, issued/expiry, token ID); decoder memvalidasi issuer serta audience. Jangan mengandalkan role yang tertanam lama sebagai satu-satunya otorisasi. Membership/role diperiksa terhadap state aktif server-side.

## Alur autentikasi

```mermaid
sequenceDiagram
    actor User
    participant Browser
    participant API as Spring Security API
    participant DB as PostgreSQL
    User->>Browser: Kirim kredensial melalui HTTPS
    Browser->>API: POST /auth/login
    API->>DB: Cari user dan verifikasi hash
    DB-->>API: User aktif
    API->>DB: Simpan hash refresh token + session family
    API-->>Browser: Access JWT + Set-Cookie HttpOnly refresh
    Browser->>API: API request dengan bearer access token
    API->>DB: Validasi membership/izin tenant
    API-->>Browser: Response tenant-scoped
    Browser->>API: POST /auth/refresh + cookie + CSRF/origin checks
    API->>DB: Rotasi token secara atomik; deteksi reuse
    API-->>Browser: Access baru + refresh cookie baru
    Browser->>API: POST /auth/logout
    API->>DB: Cabut session/token family
    API-->>Browser: Hapus cookie
```

## RBAC dan izin awal

Role tenant: `ORG_ADMIN`, `OPERATIONS_MANAGER`, `SUPERVISOR`, `TECHNICIAN`, `AUDITOR`. `SUPER_ADMIN` adalah platform role, bukan membership role yang otomatis memberi semua hak tenant.

| Kapabilitas | Platform Super Admin | Org Admin | Operations Manager | Supervisor | Technician | Auditor |
| --- | --- | --- | --- | --- | --- | --- |
| Platform organization administration | Ya, namespace platform terpisah | Tidak | Tidak | Tidak | Tidak | Tidak |
| Kelola profil, anggota, role tenant | Dukungan platform sesuai tindakan audit | Ya | Tidak | Tidak | Tidak | Tidak |
| Baca dashboard tenant | Hanya dukungan terotorisasi | Ya | Ya | Ya | Terbatas | Read-only |
| Baca aset tenant | Hanya jalur platform eksplisit | Ya | Ya | Ya | Sesuai kebutuhan kerja | Ya |
| Ubah/arsip aset | Hanya jalur platform eksplisit | Ya | Ya | Terbatas | Tidak | Tidak |
| Ajukan permintaan | Dengan identitas aktor jelas | Ya | Ya | Ya | Ya | Tidak |
| Review/setujui/tolak permintaan | Hanya sesuai aksi platform dan audit | Ya | Ya | Ya | Tidak | Tidak |
| Buat/assign work order | Hanya jalur platform eksplisit | Ya | Ya | Ya | Tidak | Tidak |
| Update work order | Sesuai privilege eksplisit | Ya | Ya | Ya | Hanya assignment sendiri | Tidak |
| Verifikasi hasil | Hanya jalur platform eksplisit | Ya | Ya | Ya | Tidak | Tidak |
| Baca laporan/audit | Platform sesuai kebutuhan operasional | Ya | Ya | Terbatas | Tidak | Read-only |
| Mutasi/hapus audit log | Tidak melalui aplikasi | Tidak | Tidak | Tidak | Tidak | Tidak |

Karyawan aktif selain Auditor boleh mengajukan permintaan dan melihat permintaan miliknya. `TECHNICIAN` mendapat izin tambahan untuk assignment sendiri. Query list harus memfilter ownership/role sesuai use case; permission generik `READ` tidak berarti dapat melihat semua data tenant.

## Kontrol tenant isolation

- Setiap route tenant membawa `organizationId`; backend memvalidasi bahwa caller memiliki membership aktif atau platform privilege yang eksplisit.
- Gunakan tenant context yang dibuat dari principal dan membership tervalidasi; jangan memakai nilai `organizationId` kiriman klien tanpa pemeriksaan.
- Semua repository query domain tenant menerima organization scope wajib; hindari query `findById(id)` tanpa tenant filter untuk resource tenant.
- Gunakan composite FK `(organization_id, resource_id)` pada relasi antar data tenant agar database menolak relasi silang tenant.
- Assignment, reporter, author, notification recipient, dan file download divalidasi terhadap membership/ownership yang relevan.
- Write/read terikat tenant dalam satu transaksi; resource yang tidak dapat diakses tidak boleh bocor melalui agregat, count, autocomplete, export, error message, atau timing yang tidak perlu.
- Tambahkan tes negatif lintas tenant untuk GET, list, update, delete/archive, assignment, attachment, report dan notification.
- PostgreSQL RLS belum dipilih untuk MVP: application scoping + composite FK + tes menjadi baseline, karena RLS memerlukan manajemen tenant context yang benar pada connection pool. Keputusan ini memiliki risiko pertahanan berlapis lebih rendah dan harus ditinjau sebelum deployment yang menangani data nyata.

## Validasi dan perlindungan resource

- DTO + Bean Validation untuk seluruh input; SQL melalui parameter binding/JPA, bukan konkatenasi input.
- Frontend escaping tidak menggantikan encoding output, sanitasi konten yang memang menerima rich text, dan policy CSP yang sesuai.
- Refresh/logout memvalidasi Origin dan token CSRF; konfigurasi CORS allowlist dan secure headers tetap perlu dilengkapi sebelum deployment.
- Rate limit registrasi, login, reset password, dan pembuatan undangan menggunakan Redis; bila Redis gagal, endpoint yang dilindungi mengembalikan `503` dan tidak melanjutkan operasi.
- Upload: allowlist tipe/ukuran, inspeksi konten seperlunya, nama object acak, bucket privat, download terotorisasi, batas waktu/kuota; jangan mempercayai filename atau MIME dari klien.
- CSV: escape formula-leading values; pagination dan row limit server-side.
- Gunakan optimistic locking pada perubahan workflow dan validasi transisi di domain service.
- Dependency dan image scanning masuk ke fase DevOps; temuan nyata ditriase, bukan diklaim aman hanya karena scan berjalan.

## Audit, logging, secret, dan privasi

- Catat aktor, organisasi, action, entity type/ID, waktu, correlation ID, serta metadata perubahan allowlisted.
- Jangan menaruh password, access/refresh/reset/invite token, cookie, secret, file content, atau data sensitif berlebih dalam audit/log.
- Audit service hanya append; runtime database role tidak memiliki UPDATE/DELETE pada tabel audit; migration role terpisah.
- Log terstruktur dengan correlation ID; error untuk pengguna tidak memuat stack trace/SQL. Log keamanan tetap tidak menyimpan rahasia.
- Secret di luar repository melalui environment/secret manager; `.env.example` hanya berisi nama variabel dan contoh non-rahasia.
- Retensi audit, file, reset token, serta proses penghapusan data harus diputuskan sebelum data personal nyata diproses.

## Risiko dan verifikasi wajib

| Risiko | Kontrol desain | Tes/review yang diperlukan |
| --- | --- | --- |
| IDOR/cross-tenant access | Tenant-scoped services/repositories dan composite FK | Tes negatif antar dua organisasi pada semua resource dan report. |
| Privilege escalation | RBAC server-side, role scope platform terpisah | Tes setiap role untuk endpoint yang ditolak dan perubahan role. |
| Refresh token theft/reuse | Opaque hashed token, rotation, family revocation | Tes rotasi normal, reuse, logout, reset, expired dan replay. |
| CSRF pada refresh/logout | SameSite, Origin check dan CSRF token | Browser E2E untuk origin tepercaya dan tidak tepercaya. |
| Upload malicious/oversized | Validasi server, private storage, size cap | Tes tipe palsu, ukuran, filename traversal, download tanpa izin. |
| Audit tampering/leakage | Append-only API/DB role dan metadata allowlist | Tes hak DB runtime dan inspeksi data audit/log. |
| Rate-limit bypass atau outage Redis | Batas per endpoint dengan policy terdokumentasi | Tes limit dan perilaku saat Redis unavailable; jangan fallback diam-diam. |

Dokumen ini tidak menyatakan audit keamanan atau pengujian tersebut sudah dijalankan.
