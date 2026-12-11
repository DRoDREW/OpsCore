package com.opscore.eomp.identity;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtConfigurationTests {
    private final SecretKey key = new SecretKeySpec(new byte[32], "HmacSHA256");

    @Test
    void acceptsTokensWithConfiguredIssuerAndAudience() {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        AccessTokenService tokenService = new AccessTokenService(encoder, "eomp", "eomp-api", 60);
        String token = tokenService.issue(
                        new UserEntity(UUID.randomUUID(), "user@example.test", "hash", "Test User"),
                        Instant.now())
                .value();

        assertDoesNotThrow(() -> decoder().decode(token));
    }

    @Test
    void rejectsTokensWithoutConfiguredAudience() {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        Instant now = Instant.now();
        String token = encoder.encode(JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        JwtClaimsSet.builder()
                                .issuer("eomp")
                                .audience(List.of("another-api"))
                                .subject(UUID.randomUUID().toString())
                                .issuedAt(now)
                                .expiresAt(now.plusSeconds(60))
                                .build()))
                .getTokenValue();

        assertThrows(JwtException.class, () -> decoder().decode(token));
    }

    private NimbusJwtDecoder decoder() {
        return (NimbusJwtDecoder) new JwtConfiguration().jwtDecoder(key, "eomp", "eomp-api");
    }
}
