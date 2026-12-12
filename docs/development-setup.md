# Panduan Pengembangan Lokal

## Prasyarat

- Node.js yang didukung oleh versi Next.js di `frontend/package.json`.
- Java 25 (LTS).
- Docker Engine/Desktop dengan Docker Compose untuk mode full-stack dan dependency lokal.
- Maven tidak perlu dipasang global; gunakan Maven Wrapper (`backend/mvnw.cmd` di Windows).

## Jalankan full stack dengan Docker Compose

Di root repository, salin `.env.example` menjadi `.env`, lalu ganti nilai password contoh dengan password lokal yang tidak digunakan di tempat lain. `JWT_SIGNING_SECRET` pada contoh hanya untuk penggunaan lokal; buat secret Base64 acak untuk setiap lingkungan:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
$secretBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($secretBytes)
$env:JWT_SIGNING_SECRET = [Convert]::ToBase64String($secretBytes)
$rng.Dispose()
$env:APP_REGISTRATION_ENABLED = "true"
docker compose up --build -d
docker compose ps
```

Perintah Compose memakai `JWT_SIGNING_SECRET` dan `APP_REGISTRATION_ENABLED` dari environment PowerShell yang aktif. Pendaftaran publik dinyalakan hanya untuk demo lokal ini; setelah membuat akun, matikan lalu recreate backend:

Buat akun tenant pertama melalui endpoint registrasi backend (UI saat ini tidak menyediakan halaman pendaftaran):

```powershell
$registration = @{
    fullName = "Local Admin"
    email = "admin@example.test"
    password = "replace-with-a-strong-local-password"
    organizationName = "Local Organization"
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/register `
    -ContentType "application/json" -Body $registration
```

Nonaktifkan pendaftaran publik setelah akun dibuat:

```powershell
Remove-Item Env:APP_REGISTRATION_ENABLED -ErrorAction SilentlyContinue
docker compose up -d --force-recreate backend
```

Untuk menjalankan stack tanpa registrasi, gunakan bootstrap admin satu kali melalui environment yang dikelola secara aman.

Buka frontend di `http://localhost:3000`, backend di `http://localhost:8080/actuator/health`, dan Mailpit di `http://localhost:8025`. Port semua service dipublikasikan hanya ke loopback host. PostgreSQL, Redis, dan MinIO mempertahankan volume bernama Compose.

Untuk hanya menyalakan dependency saat menjalankan backend/frontend pada host:

```powershell
docker compose up -d postgres redis minio mailpit
docker compose ps
```

Port lokal default: PostgreSQL `5432`, Redis `6379`, SMTP Mailpit `1025`, Mailpit UI `8025`, MinIO-compatible Silo API `9000`, dan Console `9001`. Image upstream MinIO pada Quay mengembalikan `401 Unauthorized`; service S3 lokal menggunakan [PGSTY Silo](https://silo.pgsty.com/docs/), yang mempertahankan kompatibilitas API MinIO untuk kebutuhan development proyek ini. Evaluasi dukungan dan storage sebelum menggunakan data produksi.

## Jalankan backend

Di PowerShell:

```powershell
$localSettings = Get-Content .env -Raw | ConvertFrom-StringData
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:$($localSettings.POSTGRES_PORT)/$($localSettings.POSTGRES_DB)"
$env:SPRING_DATASOURCE_USERNAME = $localSettings.POSTGRES_USER
$env:SPRING_DATASOURCE_PASSWORD = $localSettings.POSTGRES_PASSWORD
$env:SPRING_DATA_REDIS_HOST = "localhost"
$env:SPRING_DATA_REDIS_PORT = $localSettings.REDIS_PORT
$env:SPRING_DATA_REDIS_PASSWORD = $localSettings.REDIS_PASSWORD
$env:SMTP_HOST = "localhost"
$env:SMTP_PORT = "1025"
$env:EMAIL_FROM = $localSettings.EMAIL_FROM
$env:APP_FRONTEND_URL = $localSettings.APP_FRONTEND_URL
$env:JWT_ISSUER = $localSettings.JWT_ISSUER
$env:JWT_AUDIENCE = $localSettings.JWT_AUDIENCE
$env:APP_ALLOWED_ORIGIN = $localSettings.APP_ALLOWED_ORIGIN
$env:REFRESH_COOKIE_SECURE = "false"
Set-Location backend
.\mvnw.cmd spring-boot:run
```

Saat aplikasi mulai, Flyway menyiapkan schema `eomp`. Health endpoint dasar berada di `http://localhost:8080/actuator/health`; indikator PostgreSQL dan Redis memerlukan service terkait aktif.

Backend memerlukan `JWT_SIGNING_SECRET` berupa Base64 dari sekurangnya 32 byte acak. Buat nilai khusus lokal di PowerShell sebelum menjalankan aplikasi:

```powershell
$secretBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($secretBytes)
$env:JWT_SIGNING_SECRET = [Convert]::ToBase64String($secretBytes)
$rng.Dispose()
$env:APP_REGISTRATION_ENABLED = "false"
$env:REFRESH_COOKIE_SECURE = "false"
$env:APP_ALLOWED_ORIGIN = "http://localhost:3000"
```

`APP_REGISTRATION_ENABLED` tetap `false` secara default; aktifkan hanya untuk lingkungan lokal bila alur registrasi sedang diuji. `REFRESH_COOKIE_SECURE=false` hanya sesuai untuk pengembangan HTTP lokal. Gunakan secret manager dan HTTPS di deployment.

Reset password dan undangan mengirim email melalui SMTP. Untuk lingkungan lokal, email ditangkap Mailpit. Link memakai URL frontend (`APP_FRONTEND_URL`) dan token berada di URL fragment agar browser tidak mengirimkannya sebagai bagian request HTTP; halaman frontend penerimaan undangan/reset perlu tersedia agar alur dapat digunakan end-to-end.

### Bootstrap Super Admin satu kali

Fitur bootstrap dinonaktifkan secara default. Untuk database baru, set email dan password kuat hanya pada terminal bootstrap, jalankan aplikasi sekali, lalu nonaktifkan flag:

```powershell
$env:APP_BOOTSTRAP_SUPER_ADMIN_ENABLED = "true"
$env:APP_BOOTSTRAP_SUPER_ADMIN_EMAIL = "admin@example.com"
$securePassword = Read-Host "Password bootstrap (minimum 20 karakter)" -AsSecureString
$passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
try {
    $env:APP_BOOTSTRAP_SUPER_ADMIN_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
}
Set-Location backend
.\mvnw.cmd spring-boot:run
```

Setelah bootstrap berhasil, hentikan aplikasi dan hapus variabel tersebut sebelum menjalankan ulang:

```powershell
Remove-Item Env:APP_BOOTSTRAP_SUPER_ADMIN_ENABLED
Remove-Item Env:APP_BOOTSTRAP_SUPER_ADMIN_EMAIL
Remove-Item Env:APP_BOOTSTRAP_SUPER_ADMIN_PASSWORD
```

Aplikasi menolak bootstrap jika Super Admin sudah ada atau email bootstrap telah terpakai; password tidak dicetak ke log. Jangan mengaktifkan bootstrap pada deployment berulang.

## Jalankan frontend

Di terminal lain:

```powershell
Copy-Item frontend\.env.example frontend\.env.local
Set-Location frontend
npm run dev
```

Buka `http://localhost:3000`. Route `/api/v1/**` diteruskan ke backend melalui rewrite Next.js; nilai `BACKEND_API_URL` hanya dibaca server Next.js. Deployment yang memakai Ingress dapat merutekan path API langsung ke backend.

## Pemeriksaan lokal

```powershell
Set-Location frontend
npm run lint
npm run build
```

```powershell
Set-Location backend
.\mvnw.cmd test
```

Tes context backend memakai PostgreSQL Testcontainers dan menjalankan Flyway/JPA. Tes tersebut otomatis dilewati bila Docker tidak tersedia; tes unit tetap berjalan. Tes terarah dapat dijalankan dengan `.\mvnw.cmd '-Dtest=WorkOrderStateMachineTests,JwtConfigurationTests,PasswordResetTokenEntityTests' test`. Rate limit menggunakan Redis dan fail-closed dengan `503` jika Redis tidak tersedia; health endpoint juga memeriksa PostgreSQL dan Redis.

Playwright E2E tersedia melalui `npm run test:e2e` dari folder `frontend`; konfigurasi akan menjalankan Next.js dan memerlukan backend lokal, PostgreSQL, serta Redis yang aktif. Gunakan database khusus pengujian dan aktifkan `APP_REGISTRATION_ENABLED=true` hanya pada backend lokal untuk membuat akun skenario uji.

## CI/CD dan keamanan container

GitHub Actions menjalankan tes backend/frontend, E2E termasuk pemeriksaan aksesibilitas, audit npm, Trivy dependency/config/image scans, dan Docker builds. Untuk SonarQube Cloud, set repository variable `SONAR_HOST_URL` ke `https://sonarcloud.io` dan repository secret `SONAR_TOKEN` ke token analisis; `sonar-project.properties` menentukan project key `DRoDREW_OpsCore` dan organization `drodrew`. Aktifkan CI-based analysis pada project SonarCloud (nonaktifkan Automatic Analysis) agar scanner GitHub Actions dapat mengunggah hasil. Job CI mengambil seluruh riwayat Git agar deteksi new-code dan blame Sonar akurat. CI menghasilkan laporan JaCoCo (`backend/target/site/jacoco/jacoco.xml`) dan LCOV (`frontend/coverage/lcov.info`) untuk metrik coverage Sonar. Tanpa host atau token, job memberi notifikasi bahwa analisis dilewati. Release yang dipublikasikan diverifikasi dan dipindai sebelum image ditandai `sha-<commit>` lalu dikirim ke GHCR menggunakan `GITHUB_TOKEN` dengan izin package write.

CD pada Phase 6 hanya memublikasikan image terverifikasi. Kubernetes, Helm, ArgoCD, deployment otomatis, dan rollback tetap cakupan Phase 7. MinIO tersedia di Compose, tetapi integrasi upload aplikasi belum termasuk Phase 2.
