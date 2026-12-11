# ADR-005: File disimpan di object storage privat, metadata di PostgreSQL

- Status: Diusulkan untuk MVP
- Tanggal: 2026-12-11

> Risiko operasional: repository MinIO OSS telah diarsipkan dan distribusi image berpindah dari Docker Hub. Image komunitas hanya digunakan untuk development lokal; evaluasi pengganti yang dipelihara sebelum deployment atau pemrosesan data nyata.

## Konteks

Aset, permintaan, dan work order memerlukan dokumen, foto, serta bukti. Menaruh binary di row relasional memperbesar backup dan membebani query; bucket publik dapat membuka dokumen tenant.

## Keputusan

Gunakan interface S3-compatible: MinIO untuk pengembangan lokal dan object storage privat pada deployment. PostgreSQL menyimpan metadata dan relasi file tenant-scoped. Upload/download melewati validasi dan authorization aplikasi; presigned URL hanya boleh diperkenalkan setelah policy expiry/access disetujui.

## Konsekuensi

- Database backup tidak memuat konten file; backup dan retensi object storage perlu direncanakan terpisah.
- Metadata file harus tenant-scoped dan memakai object key yang tidak berasal dari path pengguna.
- Validasi ukuran/jenis, akses privat, pemindaian bila tersedia, dan proses penghapusan perlu diuji.
- Implementasi harus menangani orphan objects ketika operasi storage gagal atau transaksi database rollback.

## Alternatif

- Simpan binary di PostgreSQL: ditolak untuk MVP karena tidak sesuai pola object storage yang diminta.
- Jadikan bucket public: ditolak karena akses lintas tenant dan kerahasiaan dokumen.
