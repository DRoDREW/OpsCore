# ADR-003: JWT access token berumur singkat dan refresh token opaque yang dirotasi

- Status: Diusulkan; detail implementasi dan konfigurasi perlu security review
- Tanggal: 2026-12-11

## Konteks

Requirement meminta access token, refresh rotation/revocation, browser frontend, dan API Spring. Refresh token yang dapat dibaca JavaScript meningkatkan dampak XSS; token bearer berumur panjang memperlambat pencabutan akses.

## Keputusan

- Spring Security memverifikasi JWT access token berumur singkat; token membawa identitas minimum dan tidak menjadi sumber otoritatif role tenant.
- Refresh token adalah nilai opaque acak. Database hanya menyimpan hash, masa berlaku, family/session, dan status rotasi/revokasi.
- Browser menerima refresh token melalui cookie host-only `HttpOnly`, `Secure` pada HTTPS, `SameSite=Lax`, path terbatas; access token disimpan di memori, bukan localStorage.
- Refresh/logout memvalidasi Origin dan proteksi CSRF; API berjalan same-origin melalui route proxy/Ingress.
- Reuse refresh token yang sudah diputar mencabut session family dan menghasilkan security event.
- Secret/keys berasal dari environment/secret manager, bukan repository.

## Konsekuensi

- Revocation dan rotasi memerlukan persistence serta transaksi atomik.
- Cookie auth menuntut konfigurasi CSRF, same-site deployment, dan pengujian browser.
- Access JWT dapat berlaku sampai expiry; expiry pendek membatasi jendela tersebut. Status membership tetap diperiksa server-side.
- Pengelolaan key, expiry final, CSRF mechanism dan refresh family policy belum final sebelum security review.

## Alternatif

- Refresh token di localStorage: ditolak karena terekspos langsung ke JavaScript.
- Session server-side penuh: valid, tetapi tidak memenuhi bentuk access/refresh token yang diminta tanpa adaptasi kontrak produk.
- JWT refresh token tanpa rotasi persistence: ditolak karena pencabutan dan reuse detection tidak memadai.
