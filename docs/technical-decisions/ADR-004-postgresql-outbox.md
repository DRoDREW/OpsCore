# ADR-004: PostgreSQL sebagai sumber kebenaran dan transactional outbox untuk notifikasi

- Status: Diusulkan untuk MVP
- Tanggal: 2026-12-11

## Konteks

Workflows, audit dan notifikasi harus konsisten. Broker seperti Kafka/RabbitMQ tercantum sebagai opsi lanjutan, tetapi MVP belum memiliki kebutuhan throughput atau integrasi independen yang membenarkannya.

## Keputusan

Simpan perubahan bisnis, audit event kritis, dan outbox event dalam transaksi PostgreSQL yang sama. Worker pada backend membaca outbox secara idempotent dan membuat notifikasi in-app dengan retry/backoff. PostgreSQL tetap menjadi sumber kebenaran. Redis tidak menyimpan state bisnis; pada MVP pemakaian Redis dibatasi untuk throttling yang disepakati.

## Konsekuensi

- Tidak ada broker tambahan untuk menjalankan MVP.
- Notifikasi dapat diproses setelah respons bisnis tanpa kehilangan event akibat crash di antara commit dan publish.
- Outbox perlu penguncian worker, retry, deduplikasi, monitoring, dan retensi.
- Notifikasi dapat terlambat; delivery tidak boleh diklaim sebelum terukur.
- Bila throughput, consumer independen, atau event integration meningkat, evaluasi broker dengan ADR baru.

## Alternatif

- Kirim notifikasi sinkron di transaksi/request: ditolak karena kegagalan provider dapat menahan operasi domain.
- Tambahkan Kafka/RabbitMQ dari awal: ditunda karena biaya operasional tidak sebanding dengan kebutuhan MVP saat ini.
