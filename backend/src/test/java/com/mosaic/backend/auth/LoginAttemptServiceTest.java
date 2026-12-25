package com.mosaic.backend.auth;

import com.mosaic.backend.common.TooManyRequestsException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginAttemptServiceTest {

    // A clock we can move forward by hand
    static class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-25T08:00:00Z");

        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    private void fail(LoginAttemptService s, String key, int times) {
        for (int i = 0; i < times; i++) {
            s.checkAllowed(key);
            s.recordFailure(key);
        }
    }

    @Test
    void locksAfterFiveFailures() {
        LoginAttemptService s = new LoginAttemptService(new TestClock());
        fail(s, "ip|a@test.com", 5);
        assertThrows(TooManyRequestsException.class, () -> s.checkAllowed("ip|a@test.com"));
    }

    @Test
    void fourFailuresDoNotLock() {
        LoginAttemptService s = new LoginAttemptService(new TestClock());
        fail(s, "ip|a@test.com", 4);
        assertDoesNotThrow(() -> s.checkAllowed("ip|a@test.com"));
    }

    @Test
    void otherKeysAreNotAffected() {
        LoginAttemptService s = new LoginAttemptService(new TestClock());
        fail(s, "ip|a@test.com", 5);
        assertDoesNotThrow(() -> s.checkAllowed("ip|b@test.com"));
    }

    @Test
    void lockExpiresAfterFifteenMinutes() {
        TestClock clock = new TestClock();
        LoginAttemptService s = new LoginAttemptService(clock);
        fail(s, "ip|a@test.com", 5);
        clock.advance(Duration.ofMinutes(16));
        assertDoesNotThrow(() -> s.checkAllowed("ip|a@test.com"));
    }

    @Test
    void successResetsTheCounter() {
        LoginAttemptService s = new LoginAttemptService(new TestClock());
        fail(s, "ip|a@test.com", 4);
        s.reset("ip|a@test.com");
        fail(s, "ip|a@test.com", 4);
        assertDoesNotThrow(() -> s.checkAllowed("ip|a@test.com"));
    }
}