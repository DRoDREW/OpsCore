# ADR-002: Shared-schema tenancy dengan scope aplikasi dan composite foreign keys

- Status: Diusulkan; wajib ditinjau sebelum data nyata digunakan
- Tanggal: 2026-12-11

## Konteks

MVP memerlukan isolasi organisasi, tetapi jumlah tenant/beban belum diketahui. Shared PostgreSQL schema lebih sederhana untuk operasi dan laporan lintas domain daripada database/schema terpisah per organisasi. Kebocoran lintas tenant adalah risiko kritis.

## Keputusan

Gunakan shared schema. Setiap tabel tenant memiliki `organization_id`; semua use case dan repository tenant diwajibkan menerima organization scope yang telah diverifikasi. Terapkan unique key dan composite foreign key yang menyertakan `organization_id` untuk relasi antar-record tenant. Membership dan platform privilege diperiksa server-side. PostgreSQL RLS tidak masuk baseline MVP, tetapi keputusan ini harus ditinjau sebelum penggunaan data nyata.

## Konsekuensi

- Mudah menjalankan migrasi, transaksi, dan query laporan dalam satu PostgreSQL.
- Composite FK membantu mencegah relasi lintas organisasi, tetapi tidak menggantikan authorization query.
- Query tanpa tenant scope tetap berisiko; review dan tes negatif wajib.
- Tidak memperoleh defense-in-depth RLS. Jika skala/regulasi/ancaman berubah, evaluasi RLS atau isolasi schema/database.
- Operasi super-admin harus melewati jalur platform eksplisit dan diaudit, bukan menghapus tenant filter secara umum.

## Alternatif

- Schema/database per tenant: belum diperlukan dan memperberat migrasi/operasional.
- RLS untuk seluruh query sejak awal: ditunda karena memerlukan pengaturan tenant context yang aman dan konsisten pada connection pool; evaluasi ulang sebelum data riil.
