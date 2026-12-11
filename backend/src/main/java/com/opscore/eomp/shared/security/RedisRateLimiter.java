package com.opscore.eomp.shared.security;

import com.opscore.eomp.identity.TokenHasher;
import com.opscore.eomp.shared.api.ApiException;
import java.time.Duration;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class RedisRateLimiter {
    private static final DefaultRedisScript<Long> INCREMENT_WITH_EXPIRY = new DefaultRedisScript<>(
            """
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            return count
            """,
            Long.class);

    private final StringRedisTemplate redisTemplate;

    public RedisRateLimiter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void enforce(String bucket, String identifier, int limit, Duration window) {
        String key = "eomp:rate-limit:" + bucket + ":" + TokenHasher.sha256(identifier);
        Long count;
        try {
            count = redisTemplate.execute(
                    INCREMENT_WITH_EXPIRY,
                    List.of(key),
                    Long.toString(window.toSeconds()));
        } catch (DataAccessException exception) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "RATE_LIMIT_UNAVAILABLE",
                    "Authentication protection is temporarily unavailable.");
        }
        if (count == null) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "RATE_LIMIT_UNAVAILABLE",
                    "Authentication protection is temporarily unavailable.");
        }
        if (count > limit) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED", "Too many requests; try again later.");
        }
    }
}
