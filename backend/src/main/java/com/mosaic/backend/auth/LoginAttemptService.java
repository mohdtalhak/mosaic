package com.mosaic.backend.auth;

import com.mosaic.backend.common.TooManyRequestsException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

// Remembers failed attempts in memory. After 5 failures within 15 minutes, that key is locked for 15 minutes.
@Service
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final Duration LOCK = Duration.ofMinutes(15);
    private static final int CLEANUP_ABOVE = 10_000;

    private record Entry(int failures, Instant firstFailure, Instant lockedUntil) {}

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {      // the clock can be replaced in tests
        this.clock = clock;
    }

    public void checkAllowed(String key) {
        Entry e = entries.get(key);
        Instant now = clock.instant();
        if (e != null && e.lockedUntil() != null && now.isBefore(e.lockedUntil())) {
            throw new TooManyRequestsException(Duration.between(now, e.lockedUntil()).toSeconds() + 1);
        }
    }

    public void recordFailure(String key) {
        Instant now = clock.instant();
        if (entries.size() > CLEANUP_ABOVE) {
            entries.values().removeIf(e -> now.isAfter(e.firstFailure().plus(WINDOW))
                    && (e.lockedUntil() == null || now.isAfter(e.lockedUntil())));
        }
        entries.compute(key, (k, e) -> {
            boolean stale = e == null
                    || now.isAfter(e.firstFailure().plus(WINDOW))
                    || (e.lockedUntil() != null && !now.isBefore(e.lockedUntil()));
            if (stale) {
                return new Entry(1, now, null);
            }
            int failures = e.failures() + 1;
            return new Entry(failures, e.firstFailure(), failures >= MAX_FAILURES ? now.plus(LOCK) : null);
        });
    }

    public void reset(String key) {
        entries.remove(key);
    }
}