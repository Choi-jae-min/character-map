package com.example.charactermap.security;

import com.example.charactermap.common.ApiError;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 짧은 시간에 너무 많은 요청 막기 (정책 13장). 서버 메모리에만 두고, 서버가 하나라서 이걸로 충분하다.
 * 키마다 최근 요청 시각을 들고 있다가 창(window)보다 오래된 건 버린다.
 */
@Component
public class RateLimiter {
    /** 이름, 창 안에서 허용 횟수, 창 길이(초) */
    public enum Rule {
        LOGIN_IP(20, 300), LOGIN_NAME(5, 300),
        SIGNUP_IP(5, 3600),
        MAIL_IP(5, 3600), MAIL_TO(3, 3600),
        INVITE_USER(20, 3600);

        final int max;
        final long windowMs;

        Rule(int max, long windowSec) {
            this.max = max;
            this.windowMs = windowSec * 1000;
        }
    }

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** 넘으면 429. 넘지 않으면 이번 요청을 센다. */
    public void check(Rule rule, String key) {
        if (key == null || key.isBlank()) return;
        long now = clock.millis();
        Deque<Long> q = hits.computeIfAbsent(rule + ":" + key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() >= rule.windowMs) q.pollFirst();
            if (q.size() >= rule.max) throw ApiError.tooMany();
            q.addLast(now);
        }
        if (hits.size() > 50_000) sweep(now);
    }

    /** 오래된 키 정리 (메모리가 끝없이 늘지 않게). */
    private void sweep(long now) {
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                Long last = e.getValue().peekLast();
                return last == null || now - last > 3_600_000;
            }
        });
    }

    /** 시험에서 쓴다. */
    public void reset() {
        hits.clear();
    }
}
