# ADR-001: Mulai dengan modular monolith

- Status: Diusulkan untuk disetujui sebelum Phase 2
- Tanggal: 2026-12-11

## Konteks

EOMP memiliki domain yang dapat dipisahkan (identity, organisasi, aset, maintenance, work order, notifikasi, audit, reporting), tetapi proyek masih pada tahap awal dan belum memiliki kebutuhan deployment/skalabilitas independen. Microservices sekarang akan menambah operasi, komunikasi jaringan, konsistensi terdistribusi, dan biaya pengujian tanpa bukti kebutuhan.

## Keputusan

Bangun satu backend Spring Boot modular monolith dengan batas package-by-feature, kontrak use case yang eksplisit, kepemilikan tabel per modul, dan PostgreSQL bersama. Frontend Next.js merupakan aplikasi terpisah. Modul backend tidak mengakses repository modul lain secara langsung. Pemecahan layanan dapat dipertimbangkan hanya jika kebutuhan operasional terukur membenarkannya.

## Konsekuensi

- Transaksi domain lintas langkah dapat memakai transaksi database tunggal.
- Pengujian dan setup lokal lebih sederhana daripada distributed system.
- Disiplin batas modul dan dependency tetap diperlukan agar modularitas tidak hanya nama package.
- Skalasi backend awal dilakukan sebagai satu unit; domain belum dapat dirilis/diskalakan mandiri.
- Event/outbox dapat menjadi batas integrasi awal tanpa message broker.

## Alternatif yang dipertimbangkan

- Microservices sejak awal: ditolak karena menambah kompleksitas dan melanggar prinsip MVP.
- Satu package tanpa batas domain: ditolak karena meningkatkan coupling dan menghambat evolusi.
