package com.bistrobyte.user.security;

import com.bistrobyte.user.exception.LoginLockedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brute-force protection for /api/auth/login: after {@code max-attempts} wrong passwords in a row the
 * account is locked for {@code lock-minutes}. A successful login resets the counter.
 */
@Component
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    private record Attempts(int failures, Instant lockedUntil) {}

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final Duration lockDuration;

    public LoginAttemptService(
            @Value("${security.login.max-attempts:5}") int maxAttempts,
            @Value("${security.login.lock-minutes:5}") long lockMinutes) {
        this.maxAttempts = maxAttempts;
        this.lockDuration = Duration.ofMinutes(lockMinutes);
    }

    /** Throws {@link LoginLockedException} if this login is currently locked. */
    public void checkNotLocked(String login) {
        Attempts a = attempts.get(key(login));
        if (a != null && a.lockedUntil() != null && a.lockedUntil().isAfter(Instant.now())) {
            long seconds = Duration.between(Instant.now(), a.lockedUntil()).toSeconds() + 1;
            throw new LoginLockedException(seconds);
        }
    }

    public void onFailure(String login) {
        Attempts updated = attempts.compute(key(login), (k, a) -> {
            int failures = (a == null || a.lockedUntil() != null) ? 1 : a.failures() + 1;
            if (failures >= maxAttempts) {
                return new Attempts(0, Instant.now().plus(lockDuration));
            }
            return new Attempts(failures, null);
        });
        if (updated.lockedUntil() != null) {
            log.warn("Login for '{}' locked for {} minutes after {} failed attempts", login, lockDuration.toMinutes(), maxAttempts);
        }
    }

    public void onSuccess(String login) {
        attempts.remove(key(login));
    }

    private static String key(String login) {
        return login == null ? "" : login.trim().toLowerCase(Locale.ROOT);
    }
}
