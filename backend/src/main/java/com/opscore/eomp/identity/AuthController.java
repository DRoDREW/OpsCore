package com.opscore.eomp.identity;

import com.opscore.eomp.shared.api.ApiException;
import com.opscore.eomp.shared.security.RedisRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;
    private final AuthCookieManager cookieManager;
    private final RedisRateLimiter rateLimiter;
    private final String allowedOrigin;

    public AuthController(
            AuthService authService,
            AuthCookieManager cookieManager,
            RedisRateLimiter rateLimiter,
            @Value("${app.allowed-origin}") String allowedOrigin) {
        this.authService = authService;
        this.cookieManager = cookieManager;
        this.rateLimiter = rateLimiter;
        this.allowedOrigin = allowedOrigin;
    }

    @PostMapping("/register")
    ResponseEntity<AuthenticationDtos.AuthenticationResponse> register(
            @Valid @RequestBody AuthenticationDtos.RegisterRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse response) {
        rateLimiter.enforce("register-ip", clientAddress(servletRequest), 5, Duration.ofHours(1));
        AuthService.Session session = authService.register(request);
        cookieManager.write(response, session);
        return ResponseEntity.status(HttpStatus.CREATED).body(session.response());
    }

    @PostMapping("/login")
    ResponseEntity<AuthenticationDtos.AuthenticationResponse> login(
            @Valid @RequestBody AuthenticationDtos.LoginRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse response) {
        rateLimiter.enforce("login-ip", clientAddress(servletRequest), 20, Duration.ofMinutes(15));
        rateLimiter.enforce(
                "login-email",
                request.email().trim().toLowerCase(java.util.Locale.ROOT),
                8,
                Duration.ofMinutes(15));
        AuthService.Session session = authService.login(request);
        cookieManager.write(response, session);
        return ResponseEntity.ok(session.response());
    }

    @PostMapping("/password/forgot")
    ResponseEntity<AuthenticationDtos.MessageResponse> requestPasswordReset(
            @Valid @RequestBody AuthenticationDtos.PasswordResetRequest request,
            HttpServletRequest servletRequest) {
        rateLimiter.enforce("password-reset-ip", clientAddress(servletRequest), 10, Duration.ofHours(1));
        rateLimiter.enforce(
                "password-reset-email",
                request.email().trim().toLowerCase(java.util.Locale.ROOT),
                3,
                Duration.ofHours(1));
        authService.requestPasswordReset(request.email());
        return ResponseEntity.accepted()
                .body(new AuthenticationDtos.MessageResponse(
                        "If an active account matches that email, password reset instructions will be sent."));
    }

    @PostMapping("/password/reset")
    ResponseEntity<AuthenticationDtos.MessageResponse> resetPassword(
            @Valid @RequestBody AuthenticationDtos.PasswordResetConfirmRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(new AuthenticationDtos.MessageResponse("Password has been reset."));
    }

    @PostMapping("/refresh")
    ResponseEntity<AuthenticationDtos.AuthenticationResponse> refresh(
            @CookieValue(name = AuthCookieManager.REFRESH_COOKIE, required = false) String refreshToken,
            @CookieValue(name = AuthCookieManager.CSRF_COOKIE, required = false) String csrfCookie,
            HttpServletRequest request,
            HttpServletResponse response) {
        verifyCsrf(request, csrfCookie);
        AuthService.RefreshResult result = authService.refresh(refreshToken);
        if (!result.successful()) {
            cookieManager.clear(response);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Refresh token is invalid or expired.");
        }
        cookieManager.write(response, result.session());
        return ResponseEntity.ok(result.session().response());
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(
            @CookieValue(name = AuthCookieManager.REFRESH_COOKIE, required = false) String refreshToken,
            @CookieValue(name = AuthCookieManager.CSRF_COOKIE, required = false) String csrfCookie,
            HttpServletRequest request,
            HttpServletResponse response,
            @AuthenticationPrincipal Jwt principal) {
        verifyCsrf(request, csrfCookie);
        authService.logout(refreshToken, UUID.fromString(principal.getSubject()));
        cookieManager.clear(response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/invitations/accept")
    ResponseEntity<AuthenticationDtos.AuthenticationResponse> acceptInvitation(
            @Valid @RequestBody AuthenticationDtos.InvitationAcceptRequest request, HttpServletResponse response) {
        AuthService.Session session = authService.acceptInvitation(request);
        cookieManager.write(response, session);
        return ResponseEntity.ok(session.response());
    }

    private void verifyCsrf(HttpServletRequest request, String csrfCookie) {
        String origin = request.getHeader("Origin");
        String csrfHeader = request.getHeader("X-CSRF-Token");
        if (!allowedOrigin.equals(origin)
                || csrfCookie == null
                || csrfHeader == null
                || !TokenHasher.constantTimeEquals(csrfCookie, csrfHeader)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CSRF_VALIDATION_FAILED", "Request origin validation failed.");
        }
    }

    private static String clientAddress(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
