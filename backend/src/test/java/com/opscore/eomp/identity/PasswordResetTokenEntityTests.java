package com.opscore.eomp.identity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PasswordResetTokenEntityTests {
    @Test
    void tokenIsSingleUseAndExpires() {
        Instant now = Instant.now();
        UserEntity user = new UserEntity(UUID.randomUUID(), "user@example.test", "hash", "Test User");
        PasswordResetTokenEntity token =
                new PasswordResetTokenEntity(UUID.randomUUID(), user, "hashed-token", now.plusSeconds(60));

        assertTrue(token.isUsableAt(now));
        token.markUsed(now);
        assertFalse(token.isUsableAt(now));
        assertFalse(token.isUsableAt(now.plusSeconds(61)));
    }

}
