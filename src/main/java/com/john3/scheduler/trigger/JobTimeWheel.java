package com.john3.scheduler.trigger;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 60 格秒级时间轮：把近 1 分钟内的触发任务放进对应格子，每秒转动一格。
 * 扫表作为超时/延迟任务的兜底，时间轮负责精确触发，两者用幂等 key 去重。
 */
@Slf4j
@Component
public class JobTimeWheel {

    private static final int BUCKETS = 60;

    private final Queue<WheelTask>[] buckets = new Queue[BUCKETS];
    private final AtomicInteger tick = new AtomicInteger();

    @SuppressWarnings("unchecked")
    public JobTimeWheel() {
        for (int i = 0; i < BUCKETS; i++) {
            buckets[i] = new ConcurrentLinkedQueue<>();
        }
    }

    public void schedule(LocalDateTime triggerTime, Runnable task) {
        long delay = Duration.between(LocalDateTime.now(), triggerTime).getSeconds();
        if (delay < 0) delay = 0;
        if (delay >= BUCKETS) {
            // 超出时间轮范围的任务交给扫表兜底
            return;
        }
        int index = Math.floorMod(tick.get() + (int) delay, BUCKETS);
        buckets[index].add(new WheelTask(triggerTime, task));
    }

    @Scheduled(fixedDelay = 1000)
    public void tick() {
        int index = Math.floorMod(tick.getAndIncrement(), BUCKETS);
        Queue<WheelTask> bucket = buckets[index];
        WheelTask task;
        while ((task = bucket.poll()) != null) {
            if (task.triggerTime().isAfter(LocalDateTime.now().plusNanos(500_000_000L))) {
                schedule(task.triggerTime(), task.task());
                continue;
            }
            try {
                task.task().run();
            } catch (Exception e) {
                log.error("时间轮任务执行失败", e);
            }
        }
    }

    private record WheelTask(LocalDateTime triggerTime, Runnable task) {
    }
}
