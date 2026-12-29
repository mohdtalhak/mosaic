package com.mosaic.backend.insights;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Simple per-company limits so one company cannot use up the free AI quota for everyone. */
@Component
public class AiRateLimiter {

    private static final long HOUR_MS = 60L * 60 * 1000;
    private final Map<String, Deque<Long>> calls = new HashMap<>();

    public synchronized void check(String bucket, Long companyId, int maxPerHour, String message) {
        long now = System.currentTimeMillis();
        Deque<Long> q = calls.computeIfAbsent(bucket + ":" + companyId, k -> new ArrayDeque<>());
        while (!q.isEmpty() && now - q.peekFirst() > HOUR_MS) {
            q.pollFirst();
        }
        if (q.size() >= maxPerHour) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, message);
        }
        q.addLast(now);
    }
}