package com.john3.executor.governance;

import com.john3.executor.config.ExecutorProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** 执行器侧简易熔断：连续失败达到阈值后暂停消费 30 秒 */
@Component
@RequiredArgsConstructor
public class ExecutorCircuitBreaker {

    private final ExecutorProperties properties;
    private final Map<String, State> states = new ConcurrentHashMap<>();

    public boolean allow(String group) {
        State state = states.computeIfAbsent(group, key -> new State());
        if (state.consecutiveFailures.get() < properties.getFailureThreshold()) return true;
        return state.lastFailure != null
                && Instant.now().isAfter(state.lastFailure.plusSeconds(30))
                && reset(group);
    }

    public void success(String group) {
        states.computeIfAbsent(group, key -> new State()).consecutiveFailures.set(0);
    }

    public void failure(String group) {
        State state = states.computeIfAbsent(group, key -> new State());
        state.consecutiveFailures.incrementAndGet();
        state.lastFailure = Instant.now();
    }

    private boolean reset(String group) {
        State state = states.get(group);
        state.consecutiveFailures.set(0);
        state.lastFailure = null;
        return true;
    }

    private static final class State {
        private final AtomicInteger consecutiveFailures = new AtomicInteger();
        private volatile Instant lastFailure;
    }
}
