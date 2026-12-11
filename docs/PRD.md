# Enterprise Operations Management Platform (EOMP)

## Status dokumen

- Fase: 0 — Product Discovery and Planning
- Status: Disetujui sebagai dasar Phase 1; keputusan terbuka dirinci pada dokumen arsitektur.
- Tujuan: Menyepakati kebutuhan dan batas MVP sebelum desain arsitektur rinci atau implementasi.
- Catatan: Target kinerja dan beberapa keputusan teknis di bawah adalah usulan awal, bukan hasil pengujian.

## 1. Ringkasan produk

EOMP adalah aplikasi web untuk mengelola operasi organisasi dalam satu tempat: aset, permintaan pemeliharaan, penugasan teknisi, work order, dan pelaporan. Produk ditujukan untuk organisasi yang saat ini mengandalkan spreadsheet dan komunikasi terpisah sehingga sulit mengetahui status pekerjaan, menjaga akuntabilitas, dan mengenali masalah yang berulang.

### Tujuan

1. Memusatkan catatan aset dan aktivitas pemeliharaan.
2. Menyediakan alur yang dapat dilacak dari pelaporan masalah hingga verifikasi penyelesaian.
3. Membatasi akses sesuai organisasi, peran, dan tanggung jawab pengguna.
4. Menampilkan metrik operasional dari data aplikasi yang sebenarnya.
5. Menjadi proyek portofolio yang menunjukkan praktik rekayasa perangkat lunak full-stack dan operasi yang profesional.

### Bukan tujuan MVP

- Memecah aplikasi menjadi microservices.
- Menyediakan integrasi ERP, procurement, IoT, atau sistem eksternal.
- Menjalankan deployment cloud produksi atau menjanjikan SLA produksi.
- Menerapkan service mesh, event streaming, atau infrastruktur multi-region sebelum ada kebutuhan terukur.

## 2. Pengguna dan persona

| Persona | Kebutuhan utama | Batasan dan perhatian |
| --- | --- | --- |
| Super Administrator | Mengelola organisasi dan konfigurasi platform serta membantu operasi platform. | Akses lintas organisasi bersifat istimewa, harus dibatasi dan diaudit. |
| Organization Administrator | Mengelola profil organisasi, anggota, peran, aset, dan konfigurasi tenant. | Hanya mengelola organisasi yang menjadi kewenangannya. |
| Operations Manager | Memantau kinerja operasi, menyetujui permintaan, mengatur prioritas dan work order. | Membutuhkan ringkasan lintas aset dan pekerjaan dalam organisasinya. |
| Supervisor | Meninjau permintaan, menugaskan teknisi, dan memverifikasi pekerjaan. | Tidak boleh mengakses data organisasi lain. |
| Technician / Employee | Melaporkan masalah; teknisi melihat dan memperbarui pekerjaan yang ditugaskan. | Hak teknisi dan pelapor dibatasi sesuai penugasan dan kebijakan organisasi. |
| Auditor / Read-only Viewer | Membaca laporan dan riwayat yang diizinkan. | Tidak dapat mengubah data operasional atau administrasi. |

## 3. Ruang lingkup dan prioritas

### MVP

- Login/logout, akun yang diundang atau diaktifkan, penyimpanan kata sandi yang aman, token akses dan refresh yang dapat dicabut, serta alur reset kata sandi.
- Organisasi, keanggotaan, undangan, penetapan peran, dan isolasi data tenant.
- Peran dan izin dasar untuk enam role yang ditentukan dalam requirement.
- Direktori aset: kategori, lokasi, status/kondisi, pencarian, filter, pengurutan, pagination, dan arsip.
- Permintaan pemeliharaan: pengajuan, prioritas, review, persetujuan/penolakan dengan alasan, penugasan, komentar, lampiran, resolusi, dan riwayat status.
- Work order dari permintaan yang disetujui: penugasan teknisi, tenggat, checklist, pembaruan progres, bukti, laporan penyelesaian, dan verifikasi supervisor.
- Profil teknisi dasar, spesialisasi, ketersediaan, dan daftar pekerjaan yang ditugaskan.
- Dashboard berisi hitungan/status dan tren dasar yang dihitung dari data backend.
- Notifikasi dalam aplikasi untuk peristiwa kerja utama.
- Audit log untuk tindakan autentikasi dan perubahan penting.
- Laporan operasional dasar dengan ekspor CSV.
- Antarmuka responsif untuk dashboard, aset, permintaan, work order, anggota tim, notifikasi, laporan, audit log, dan pengaturan organisasi.
- Dokumentasi setup lokal, kontrak API, keputusan arsitektur penting, serta tes untuk alur dan kontrol akses kritis.

### Setelah MVP / opsional

- QR code untuk identifikasi aset.
- Notifikasi email dan integrasi penyedia email.
- Ekspor PDF dan laporan biaya pemeliharaan.
- Analitik lanjutan, peramalan, serta dashboard yang dapat dikonfigurasi.
- Integrasi ERP, IoT, dan sinkronisasi sistem eksternal.
- Kafka/RabbitMQ untuk kebutuhan pemrosesan asinkron yang telah terbukti.
- Istio/service mesh, Terraform untuk infrastruktur cloud, dan deployment multi-region.
- Dukungan bahasa tambahan dan kustomisasi mendalam tiap organisasi.

### Kriteria batas MVP

Fitur masuk MVP jika dibutuhkan untuk menjalankan alur inti secara aman dari pelaporan masalah hingga penyelesaian terverifikasi, atau untuk membuktikan alur itu dapat dioperasikan dan diuji. Integrasi dan optimisasi yang tidak dibutuhkan untuk alur tersebut ditunda. Item opsional tetap memerlukan keputusan dan acceptance criteria tersendiri sebelum dikerjakan.

## 4. Peran dan matriks izin awal

Matriks ini adalah baseline least-privilege. Semua akses terhadap data tenant harus dibatasi pada organisasi aktif pengguna, kecuali operasi platform yang secara eksplisit diberikan kepada Super Administrator. Perizinan final dan cara memilih organisasi aktif akan dirinci dan divalidasi pada Phase 1.

| Kemampuan | Super Admin | Org Admin | Operations Manager | Supervisor | Technician / Employee | Auditor |
| --- | --- | --- | --- | --- | --- | --- |
| Mengelola organisasi platform | Ya | Tidak | Tidak | Tidak | Tidak | Tidak |
| Mengelola profil/pengaturan organisasi | Ya | Ya | Tidak | Tidak | Tidak | Tidak |
| Mengundang anggota dan mengubah peran tenant | Ya | Ya | Tidak | Tidak | Tidak | Tidak |
| Melihat dashboard tenant | Jika diperlukan | Ya | Ya | Ya | Ringkasan terbatas | Read-only |
| Membaca aset tenant | Ya | Ya | Ya | Ya | Ya, sesuai kebutuhan kerja | Ya |
| Membuat/mengubah/mengarsipkan aset | Ya | Ya | Ya | Terbatas | Tidak | Tidak |
| Mengajukan permintaan pemeliharaan | Ya | Ya | Ya | Ya | Ya | Tidak |
| Meninjau/menyetujui/menolak permintaan | Ya | Ya | Ya | Ya | Tidak | Tidak |
| Membuat/menugaskan work order | Ya | Ya | Ya | Ya | Tidak | Tidak |
| Memperbarui pekerjaan yang ditugaskan | Ya | Ya | Ya | Ya | Ya, hanya penugasan sendiri | Tidak |
| Memverifikasi penyelesaian | Ya | Ya | Ya | Ya | Tidak | Tidak |
| Membaca laporan/audit tenant | Ya | Ya | Ya | Terbatas | Tidak | Ya, read-only |
| Mengubah atau menghapus audit log | Tidak melalui UI operasional | Tidak | Tidak | Tidak | Tidak | Tidak |

Catatan:

- Matriks tidak memberikan akses lintas tenant hanya karena pengguna mempunyai role yang sama di tenant berbeda.
- Hak Super Administrator yang lintas tenant harus eksplisit, minimal, tercatat, dan tidak menjadi jalur akses normal untuk operasi tenant.
- Employee non-teknisi dapat mengajukan dan mengikuti permintaan miliknya, tetapi tidak otomatis dapat melihat detail semua aset atau permintaan organisasi.
- Perubahan peran dan keanggotaan harus menghasilkan audit event.

## 5. User stories dan acceptance criteria

### Organisasi dan akses

1. **Sebagai Organization Administrator, saya ingin mengundang anggota dan menetapkan peran agar akses sesuai tanggung jawab.**
   - Undangan hanya berlaku untuk organisasi administrator tersebut.
   - Tautan/token undangan memiliki masa berlaku dan hanya dapat digunakan sesuai aturan aktivasi.
   - Perubahan peran dicatat dalam audit log; role tidak dapat dinaikkan melalui manipulasi request klien.
2. **Sebagai pengguna tenant, saya hanya ingin melihat data organisasi saya agar informasi organisasi lain terlindungi.**
   - API menolak akses ke ID tenant lain, termasuk ketika ID diberikan langsung dalam URL atau body.
   - Tes integrasi membuktikan kegagalan akses lintas tenant untuk aset, permintaan, work order, dan laporan.
3. **Sebagai pengguna, saya ingin login dan memulihkan akun dengan aman.**
   - Kata sandi disimpan menggunakan algoritme hash adaptif yang disetujui.
   - Logout/revokasi mencegah penggunaan refresh token yang telah dicabut.
   - Respons reset tidak membocorkan apakah alamat email terdaftar.

### Aset dan pemeliharaan

4. **Sebagai anggota organisasi, saya ingin menemukan aset dengan pencarian dan filter agar catatan aset mudah digunakan.**
   - Hasil hanya memuat aset tenant yang berwenang.
   - Pencarian/filter/pengurutan/pagination memiliki hasil deterministik dan divalidasi.
   - Aset yang diarsipkan tidak muncul sebagai aset aktif, tetapi riwayat terkait tetap dapat ditelusuri oleh role yang berwenang.
5. **Sebagai karyawan, saya ingin mengajukan masalah pada aset agar tim operasi dapat menanganinya.**
   - Pengajuan menyimpan reporter, organisasi, waktu, judul, deskripsi, prioritas, kategori, dan referensi aset/lokasi yang valid.
   - Lampiran divalidasi menurut tipe dan batas ukuran yang dikonfigurasi.
   - Pengajuan awal berstatus `SUBMITTED` dan menghasilkan notifikasi/audit event sesuai kebijakan.
6. **Sebagai supervisor, saya ingin meninjau permintaan dan memberikan alasan saat menolak agar keputusan dapat ditindaklanjuti.**
   - Hanya role berwenang yang dapat menyetujui atau menolak.
   - Penolakan memerlukan alasan; perubahan status dan aktor tersimpan dalam riwayat.
   - Permintaan yang tidak memenuhi prasyarat tidak dapat dikonversi menjadi work order.
7. **Sebagai supervisor, saya ingin membuat work order dan menugaskan teknisi agar pekerjaan dapat dilaksanakan.**
   - Work order harus terkait dengan permintaan yang disetujui dan organisasi yang sama.
   - Teknisi yang ditugaskan adalah anggota aktif yang berwenang pada tenant tersebut.
   - Transisi status hanya mengikuti state machine yang disepakati; transisi ilegal ditolak tanpa perubahan parsial.
8. **Sebagai teknisi, saya ingin memperbarui progres dan mengirim bukti pekerjaan agar penyelesaian dapat diverifikasi.**
   - Teknisi hanya dapat memperbarui work order yang ditugaskan kepadanya, sesuai kebijakan transisi.
   - Penyelesaian menyertakan catatan/checklist yang diwajibkan dan masuk ke status verifikasi.
   - Supervisor dapat menyetujui atau mengembalikan hasil dengan alasan; perubahan tercatat.

### Visibilitas dan audit

9. **Sebagai Operations Manager, saya ingin melihat metrik operasi agar dapat memprioritaskan pekerjaan.**
   - Dashboard menyediakan filter rentang tanggal yang tervalidasi.
   - Nilai berasal dari data backend dengan cakupan tenant yang sah; UI tidak mengarang statistik.
   - Definisi metrik (misalnya rata-rata waktu resolusi dan overdue) didokumentasikan sebelum implementasi.
10. **Sebagai pengguna, saya ingin menerima notifikasi ketika pekerjaan relevan berubah.**
    - Notifikasi hanya dikirim kepada penerima yang sesuai tenant dan hubungan tugas.
    - Kegagalan pengiriman notifikasi tidak membatalkan perubahan bisnis utama; kegagalan dapat didiagnosis.
11. **Sebagai auditor, saya ingin membaca jejak perubahan agar dapat meninjau akuntabilitas.**
    - Audit event memuat aktor, organisasi, tindakan, jenis/ID entitas, waktu, dan metadata perubahan yang aman.
    - Endpoint audit bersifat read-only bagi pengguna; kredensial, token, dan rahasia tidak dicatat.
12. **Sebagai Operations Manager, saya ingin mengekspor laporan CSV agar dapat menganalisis operasi di luar aplikasi.**
    - Ekspor menghormati izin tenant, filter, pagination/batas ukuran, dan encoding yang aman.
    - Nilai keluaran diformat untuk mencegah spreadsheet formula injection.

## 6. Kebutuhan fungsional

- **FR-01 Identitas:** registrasi/aktivasi sesuai kebijakan undangan, login, logout, reset kata sandi, token akses, refresh rotation dan revocation.
- **FR-02 Otorisasi:** RBAC di backend, konteks organisasi untuk akses tenant, izin per tindakan dan kepemilikan/penugasan.
- **FR-03 Organisasi:** kelola profil, pengaturan, anggota, undangan, dan peran tenant.
- **FR-04 Aset:** CRUD/arsip sesuai izin, kategori, lokasi, status, kondisi, dokumen, pencarian, filter, pengurutan, pagination.
- **FR-05 Permintaan:** buat, review, setujui/tolak, assign, komentar, lampiran, perubahan status, catatan resolusi dan histori.
- **FR-06 Work order:** pembuatan dari permintaan disetujui, penugasan, due date, checklist, progres, bukti, penyelesaian dan verifikasi dengan transisi terkendali.
- **FR-07 Teknisi:** profil, keahlian, ketersediaan, workload, penugasan dan histori yang terlihat menurut role.
- **FR-08 Notifikasi:** in-app untuk pengajuan, penugasan, perubahan prioritas, tenggat, keterlambatan, penyelesaian, dan hasil verifikasi.
- **FR-09 Audit:** catat tindakan kritis dengan integritas dan akses baca yang dibatasi.
- **FR-10 Dashboard/laporan:** hitungan dan tren aktual, filter tanggal, laporan inventaris/riwayat/penyelesaian/performa/overdue, ekspor CSV.
- **FR-11 API:** REST berversi, DTO, validasi input, status HTTP konsisten, error terstruktur, pagination/filter/sort, OpenAPI.
- **FR-12 Antarmuka:** halaman sesuai requirement produk; setiap halaman menangani loading, error, empty, dan success state; responsive.

## 7. Kebutuhan non-fungsional dan cara verifikasi

Target di bawah adalah sasaran awal yang perlu disetujui dan diuji; bukan klaim bahwa sistem saat ini memenuhi target.

| Area | Target awal | Verifikasi |
| --- | --- | --- |
| Keamanan | Otorisasi ditegakkan server-side; tenant isolation; validasi input/upload; proteksi CSRF/CORS/header sesuai model auth; tidak ada secret di source atau log. | Tes auth/role/tenant, pemeriksaan konfigurasi, dependency/container scan, dan review threat model. |
| Integritas data | Constraint relasional untuk referensi penting; transisi status atomik; migrasi database berversi. | Tes integrasi terhadap PostgreSQL dan uji migrasi bersih. |
| Kinerja | Sasaran awal p95 < 500 ms untuk endpoint baca umum pada dataset dan beban acuan yang didokumentasikan; ekspor/report tidak boleh memblokir request tak terbatas. | Uji k6 setelah implementasi, ukur p95/p99/error rate serta CPU/memori; catat lingkungan dan beban. |
| Kapasitas | Baseline demo untuk satu deployment aplikasi modular monolith dan beberapa tenant; kapasitas final ditentukan lewat load test. | Skenario uji dan batas kapasitas dipublikasikan bersama hasil aktual. |
| Ketersediaan/pemulihan | Fokus MVP pada deployment lokal yang dapat diulang; kebijakan backup/restore ditentukan sebelum klaim penggunaan produksi. | Uji restore lokal terdokumentasi; tidak menyatakan SLA cloud tanpa validasi. |
| Aksesibilitas | Target WCAG 2.2 AA untuk alur utama sejauh komponen dan tooling mendukung. | Pemeriksaan keyboard, kontras, label/form, serta automated accessibility checks pada halaman utama. |
| Kompatibilitas | Browser desktop modern dan layout tablet/mobile; API tetap berversi. | Tes E2E pada konfigurasi browser yang dipilih dan viewport utama. |
| Observabilitas | Health/readiness, log terstruktur dan correlation ID; metrik utama dapat diekspos tanpa data sensitif. | Uji health endpoint, contoh log, dan scraping metrik di lingkungan lokal. |
| Maintainability | Modul domain terpisah, kontrak API terdokumentasi, migrasi dan tes otomatis; hindari coupling yang menghalangi ekstraksi jika kelak diperlukan. | Review struktur, CI, tes, serta ADR. |
| Privasi | Minimalkan data pribadi; retensi/penghapusan dan isi log ditetapkan sebelum penggunaan data nyata. | Review field, retensi, akses dan kebijakan data sebelum deployment non-demo. |

## 8. Usulan arsitektur dan batas domain

### Bentuk sistem

- Next.js App Router + React + TypeScript sebagai frontend web.
- Spring Boot REST API sebagai backend modular monolith.
- PostgreSQL sebagai sumber kebenaran relasional dan Flyway untuk migrasi.
- Redis untuk kebutuhan yang terukur seperti rate limiting/cache/transient state; jangan menjadikannya sumber kebenaran. Perlu validasi apakah seluruh integrasi Redis wajib sejak fondasi atau dapat diaktifkan bertahap.
- MinIO untuk object storage lokal; produksi menggunakan storage S3-compatible dengan konfigurasi dan kontrol akses yang sesuai.
- Docker Compose untuk lingkungan pengembangan; Kubernetes/Helm/ArgoCD sebagai fase deployment lanjutan, bukan prasyarat MVP berjalan secara lokal.

### Batas modul backend awal

1. Identity & Access: autentikasi, sesi/refresh token, role dan permission.
2. Organizations: tenant, anggota, undangan dan pengaturan.
3. Assets: aset, kategori dan lokasi.
4. Maintenance: permintaan, komentar, histori dan lampiran.
5. Work Orders: penugasan, checklist, bukti dan verifikasi.
6. Workforce: profil/keahlian/ketersediaan teknisi.
7. Notifications: notifikasi dalam aplikasi.
8. Audit: pencatatan aksi dan pembacaan audit.
9. Reporting & Analytics: query laporan dan definisi metrik.

Modul berinteraksi melalui kontrak aplikasi/domain yang jelas; tidak mengakses tabel modul lain secara sembarang. Pemisahan package dan aturan transaksi akan dirinci pada Phase 1.

### Alur data utama

Pengguna terautentikasi → API memeriksa identitas, role, keanggotaan, dan organisasi aktif → layanan domain memvalidasi aturan bisnis dan transisi status → transaksi PostgreSQL menyimpan perubahan → audit/notifikasi dicatat melalui mekanisme yang menjaga konsistensi → frontend mengambil tampilan melalui API berversi.

### Kandidat entitas dan hubungan konseptual

- `organizations` memiliki banyak `organization_members`, `assets`, dan konfigurasi tenant.
- `users` dapat menjadi anggota satu atau lebih organisasi melalui `organization_members`; role tenant melekat pada keanggotaan, bukan semata-mata pada user global.
- `roles` dan `permissions` mendeskripsikan izin; relasi role-permission dan penugasan role perlu difinalkan pada Phase 1.
- `asset_categories` dan `locations` mengelompokkan aset dalam lingkup tenant.
- `assets` dimiliki satu organisasi dan dapat direferensikan oleh banyak `maintenance_requests`.
- `maintenance_requests` memiliki reporter, status/prioritas, aset/lokasi opsional sesuai aturan, serta banyak `maintenance_comments` dan metadata lampiran.
- `work_orders` dibuat dari satu permintaan yang disetujui; memiliki banyak `work_order_assignments`, checklist items, evidence, serta histori transisi.
- `notifications` ditujukan kepada user dan terkait organisasi serta opsional dengan entitas operasional.
- `audit_logs` mengaitkan aktor/organisasi dengan jenis dan ID entitas yang berubah.
- `refresh_tokens` terkait user/session, dengan metadata expiry/revocation yang diperlukan untuk rotasi.
- Dokumen/file disimpan di object storage; database menyimpan metadata dan referensi, bukan konten biner.

Semua record tenant harus memiliki kaitan organisasi yang dapat diverifikasi. Strategi constraint tenant gabungan, soft delete, retensi audit, field lampiran, serta indeks akan ditetapkan dalam ERD dan ADR Phase 1.

## 9. Stack teknologi dan alasan

| Area | Usulan | Alasan / catatan |
| --- | --- | --- |
| Frontend | Next.js App Router, React, TypeScript, Tailwind CSS, shadcn/ui | Sesuai requirement; mendukung UI terstruktur dan type-safe. |
| Data/forms | TanStack Query, React Hook Form, Zod | Memisahkan state server, state form, dan validasi skema. |
| Visualisasi | Recharts, Lucide | Visualisasi dan ikon yang sesuai stack; hanya gunakan pada kebutuhan UI nyata. |
| Backend | Java 21+, Spring Boot 3+, Spring Security, Spring Data JPA, Bean Validation | Stack matang untuk API domain, validasi, persistence, dan kontrol akses. |
| API docs | Springdoc OpenAPI | Kontrak API dapat diperiksa dan digunakan frontend/test. |
| Database | PostgreSQL + Flyway | Relasional, constraint kuat, dan evolusi skema terkontrol. |
| Cache/transient | Redis | Disediakan sesuai requirement, tetapi kasus penggunaan dan dampak konsistensi harus jelas. |
| File | MinIO lokal, S3-compatible untuk target deployment | Pengembangan lokal menyerupai pola object storage tanpa memasukkan file ke database. |
| Testing | JUnit 5, Mockito, Testcontainers, Spring Boot Test; Vitest, React Testing Library, Playwright | Mencakup unit, integrasi, komponen, dan alur browser. |
| Operasi | Docker/Compose, Kubernetes, Helm, GitHub Actions, ArgoCD | Mendukung reproduksi lokal, CI, dan demonstrasi deployment bertahap. |
| Kualitas/keamanan | SonarQube, Trivy, Dependabot atau setara | Analisis kode/dependensi/image; konfigurasi aktual disesuaikan dengan fitur repo dan ketersediaan layanan. |
| Observabilitas | Actuator, Micrometer, Prometheus, Grafana, structured logging | Menghubungkan health dan metrik aplikasi dengan monitoring. |

Versi dependency, pilihan autentikasi/token, strategi session browser, detail rate limiting, dan kebutuhan masing-masing layanan akan diputuskan setelah pemeriksaan toolchain pada Phase 1/2. Tidak ada dependency yang ditambahkan pada fase perencanaan ini.

## 10. Asumsi dan pertanyaan terbuka

### Asumsi untuk perencanaan

- Produk awal adalah aplikasi web untuk satu organisasi pelanggan demo, tetapi model data dan tes harus mendukung isolasi beberapa tenant.
- Pengguna umumnya terikat pada organisasi melalui undangan; pendaftaran terbuka perlu keputusan bisnis.
- Bahasa utama UI/dokumentasi dapat dimulai dalam Bahasa Indonesia; nama API dan kode tetap mengikuti konvensi teknis berbahasa Inggris.
- In-app notification dan ekspor CSV cukup untuk MVP; email/PDF adalah ekstensi.
- Satu work order utama berasal dari satu permintaan yang disetujui; kebutuhan split/merge pekerjaan belum menjadi MVP.
- Target awal adalah demonstrasi lokal yang reproducible; klaim produksi/cloud dibuat hanya setelah deployment benar-benar diverifikasi.
- Data contoh untuk demo tidak boleh berisi informasi pribadi atau rahasia nyata.

### Perlu persetujuan/keputusan

1. Apakah satu user boleh menjadi anggota beberapa organisasi dan berpindah konteks tenant?
2. Apakah semua aset harus mempunyai lokasi, dan apakah permintaan boleh dibuat tanpa aset tertentu?
3. Apakah teknisi dapat menolak penugasan atau hanya supervisor yang dapat mengubah assignment?
4. Siapa yang boleh melihat permintaan milik pengguna lain dalam organisasi?
5. Kebijakan aktivasi akun, masa berlaku undangan/reset, serta kanal email yang digunakan.
6. Apakah Redis wajib aktif pada MVP lokal atau cukup disiapkan lalu digunakan ketika kasusnya jelas?
7. Target beban uji yang realistis dan definisi dataset/baseline untuk target p95.
8. Retensi audit log, lampiran, dan data pengguna serta proses penghapusan akun.
9. Apakah biaya pemeliharaan diperlukan untuk MVP atau ditunda bersama laporan biaya.

## 11. Milestone pengembangan

| Milestone | Hasil yang diharapkan | Gerbang keputusan |
| --- | --- | --- |
| Phase 0 — Discovery | PRD, MVP, persona, izin, stories, kebutuhan, asumsi dan risiko (dokumen ini). | Persetujuan ruang lingkup dan asumsi. |
| Phase 1 — Architecture | Diagram arsitektur, ERD, desain modul/API, security model, ADR dan keputusan pertanyaan terbuka. | Tinjau konsistensi domain, tenant isolation, dan auth sebelum coding. |
| Phase 2 — Foundation | Struktur repo, inisialisasi frontend/backend, konfigurasi lingkungan, migrasi awal, Compose, koneksi database dan integrasi yang disepakati. | Build/test minimal dan setup lokal terverifikasi. |
| Phase 3 — Core backend | Identity/RBAC/tenant, organisasi, aset, maintenance, work order dan API. | Tes integrasi termasuk akses lintas tenant dan state transition. |
| Phase 4 — Frontend | Layout, auth, dashboard, aset, maintenance, work order, team dan laporan. | Alur inti frontend terhubung ke API; state UI teruji. |
| Phase 5 — Quality | Unit/integration/E2E/security test dan laporan kualitas yang aktual. | Critical scenarios lulus; temuan yang tersisa dicatat. |
| Phase 6 — DevOps | Dockerfiles dan workflow CI/scanning yang relevan dengan repo. | Build image dan workflow benar-benar berjalan. |
| Phase 7 — Deployment | Kubernetes/Helm/ArgoCD dan panduan deployment. | Deployment lokal/target diverifikasi; status cloud dinyatakan jujur. |
| Phase 8 — Observability/performance | Metrics, dashboard, alerts, structured logs, load test dan laporan hasil. | Hasil hanya melaporkan pengukuran aktual dan lingkungannya. |
| Phase 9 — Final review | Readiness/security/technical debt review, dokumentasi dan demo. | Batasan dan item yang belum terverifikasi disetujui/dilaporkan. |

Setiap milestone dikerjakan satu per satu. Penyelesaian satu fase tidak otomatis mengizinkan fase berikutnya sebelum ditinjau.

## 12. Risiko awal dan mitigasi

| Risiko | Dampak | Mitigasi awal |
| --- | --- | --- |
| Kebocoran data antar-tenant akibat filter yang terlewat | Dampak keamanan dan privasi tinggi. | Konteks tenant wajib di service/repository, constraint yang sesuai, tes negatif lintas tenant pada tiap domain, dan review khusus sebelum rilis. |
| Matriks izin atau state workflow ambigu | Perubahan akses/pekerjaan tidak konsisten. | Setujui matriks dan state machine pada Phase 1; validasi transisi di server; simpan histori. |
| Scope melebar karena banyak teknologi enterprise | MVP tertunda dan sulit dijalankan. | Modul monolith, prioritas MVP, keputusan ADR berbasis kebutuhan, integrasi lanjutan setelah bukti kebutuhan. |
| Auth/token dan reset akun salah konfigurasi | Pengambilalihan akun atau sesi yang tidak dapat dicabut. | Threat model, keputusan token/cookie, rotasi/revokasi, batas masa berlaku, tes negatif dan review keamanan. |
| Upload file berbahaya atau membocorkan akses | Malware, XSS, atau paparan dokumen. | Validasi ukuran/jenis, nama object non-tepercaya, akses storage privat, kontrol download, dan pemindaian bila tersedia. |
| Metrik dashboard tidak memiliki definisi tunggal | Laporan menyesatkan atau saling berbeda. | Definisikan formula dan zona waktu sebelum implementasi; hitung di backend; uji kasus batas. |
| Notifikasi hilang atau menyebabkan transaksi bisnis gagal | Pengguna melewatkan pekerjaan atau operasi tidak konsisten. | Pisahkan efek notifikasi dari transaksi inti dengan mekanisme yang dapat dicoba ulang dan dipantau; jangan klaim delivery tanpa bukti. |
| Target performa tidak realistis tanpa baseline | Optimisasi prematur atau laporan tidak dapat dibandingkan. | Tetapkan dataset, lingkungan, skenario, dan ambang sebelum load test; laporkan hasil aktual termasuk error. |
| Ketergantungan CI/cloud/scan tidak tersedia | Pipeline atau deployment tertunda. | Buat CI lokal/PR yang dapat direproduksi; tandai integrasi eksternal yang belum tersedia dan jangan menyebutnya berhasil. |
| Data audit atau log berisi rahasia/pribadi | Kebocoran dan beban kepatuhan. | Allowlist metadata audit, redaksi log, kebijakan retensi, akses terbatas, dan uji inspeksi payload. |
| Dokumentasi berbeda dari implementasi | Onboarding dan operasi gagal. | Perbarui dokumentasi per fase; kaitkan klaim dengan tes/build atau bukti deployment aktual. |

## 13. Kriteria keluar Phase 0

- [x] Tujuan, persona, dan batas MVP terdokumentasi.
- [x] Peran dan izin awal serta alur utama dijabarkan.
- [x] User stories memiliki acceptance criteria yang dapat diuji.
- [x] Kebutuhan fungsional dan non-fungsional dicatat dengan cara verifikasi.
- [x] Arsitektur konseptual, kandidat entitas/relasi, dan alasan stack dijelaskan.
- [x] Milestone, asumsi, pertanyaan terbuka, dan risiko dicatat.
- [x] Pemilik produk menyetujui kelanjutan ke Phase 1; pertanyaan yang belum diputuskan tetap menjadi asumsi/risiko.

Rancangan Phase 1 berada pada `architecture.md`, `database-design.md`, `api-documentation.md`, `security.md`, dan `technical-decisions/`. Persetujuan rancangan tersebut tetap diperlukan sebelum Phase 2.
