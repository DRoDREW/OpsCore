package com.opscore.eomp.identity;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AuthCookieManager {
    public static final String REFRESH_COOKIE = "EOMP_REFRESH";
    public static final String CSRF_COOKIE = "EOMP_XSRF";
    private final boolean secure;

    public AuthCookieManager(@Value("${app.refresh-cookie-secure}") boolean secure) {
        this.secure = secure;
    }

    public void write(HttpServletResponse response, AuthService.Session session) {
        String csrfToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(UUID.randomUUID().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        ResponseCookie refreshCookie = ResponseCookie.from(REFRESH_COOKIE, session.refreshToken())
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(Duration.between(java.time.Instant.now(), session.refreshExpiresAt()))
                .build();
        ResponseCookie csrfCookie = ResponseCookie.from(CSRF_COOKIE, csrfToken)
                .httpOnly(false)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.between(java.time.Instant.now(), session.refreshExpiresAt()))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, csrfCookie.toString());
    }

    public void clear(HttpServletResponse response) {
        response.addHeader(
                HttpHeaders.SET_COOKIE,
                ResponseCookie.from(REFRESH_COOKIE, "")
                        .httpOnly(true)
                        .secure(secure)
                        .sameSite("Lax")
                        .path("/api/v1/auth")
                        .maxAge(Duration.ZERO)
                        .build()
                        .toString());
        response.addHeader(
                HttpHeaders.SET_COOKIE,
                ResponseCookie.from(CSRF_COOKIE, "")
                        .httpOnly(false)
                        .secure(secure)
                        .sameSite("Lax")
                        .path("/")
                        .maxAge(Duration.ZERO)
                        .build()
                        .toString());
    }
}
