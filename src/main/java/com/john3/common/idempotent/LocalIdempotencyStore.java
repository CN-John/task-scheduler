package com.john3.common.idempotent;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 本地模式幂等实现，单机进程内有效 */
@Component
@ConditionalOnProperty(prefix = "taskflow.idempotency", name = "store",
        havingValue = "local", matchIfMissing = true)
public class LocalIdempotencyStore implements IdempotencyStore {

    private final Map<String, Instant> keys = new ConcurrentHashMap<>();

    @Override
    public boolean acquire(String key, Duration ttl) {
        Instant now = Instant.now();
        keys.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
        return keys.putIfAbsent(key, now.plus(ttl)) == null;
    }
}
