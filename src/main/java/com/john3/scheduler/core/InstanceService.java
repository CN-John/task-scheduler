package com.john3.scheduler.core;

import com.john3.common.entity.JobDefinition;
import com.john3.common.entity.JobInstance;
import com.john3.common.enums.TriggerType;
import com.john3.common.idempotent.IdempotencyStore;
import com.john3.common.repository.JobDefinitionRepository;
import com.john3.common.repository.JobInstanceRepository;
import com.john3.common.util.CronSupport;
import com.john3.common.util.IdGenerator;
import com.john3.scheduler.dispatch.DispatchService;
import com.john3.scheduler.governance.SentinelGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** 实例生成与触发计算 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InstanceService {

    private final JobDefinitionRepository definitionRepository;
    private final JobInstanceRepository instanceRepository;
    private final IdempotencyStore idempotencyStore;
    private final DispatchService dispatchService;
    private final SentinelGuard sentinelGuard;

    /** 触发一次任务，按分片数生成实例并分发；返回生成的实例数 */
    @Transactional
    public int fire(JobDefinition definition, LocalDateTime triggerTime,
                    Long dagInstanceId, String nodeCode) {
        if (!sentinelGuard.acquire(definition.getJobCode())) {
            return 0;
        }
        triggerTime = triggerTime.truncatedTo(ChronoUnit.SECONDS);
        String key = "job:trigger:" + definition.getJobCode() + ":" + triggerTime;
        if (!idempotencyStore.acquire(key, Duration.ofMinutes(10))) {
            log.debug("任务 {} 在 {} 已触发过，跳过", definition.getJobCode(), triggerTime);
            return 0;
        }

        String traceId = IdGenerator.traceId();
        List<JobInstance> instances = new ArrayList<>();
        int total = definition.getShardingTotal() == null ? 1 : definition.getShardingTotal();
        for (int shard = 0; shard < total; shard++) {
            if (instanceRepository.existsByJobCodeAndTriggerTimeAndShardingId(
                    definition.getJobCode(), triggerTime, shard)) {
                log.warn("任务 {} 分片 {} 在 {} 已存在实例，跳过", definition.getJobCode(), shard, triggerTime);
                continue;
            }
            JobInstance instance = new JobInstance();
            instance.setJobCode(definition.getJobCode());
            instance.setTriggerTime(triggerTime);
            instance.setShardingId(shard);
            instance.setShardingTotal(total);
            instance.setTraceId(traceId);
            instance.setDagInstanceId(dagInstanceId);
            instance.setNodeCode(nodeCode);
            instances.add(instance);
        }
        instanceRepository.saveAll(instances);

        updateNextTrigger(definition, triggerTime);
        definitionRepository.save(definition);

        List<JobInstance> committed = List.copyOf(instances);
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            committed.forEach(instance -> dispatchService.dispatch(instance, definition));
                        }
                    });
        } else {
            committed.forEach(instance -> dispatchService.dispatch(instance, definition));
        }
        log.info("任务 {} 触发成功，生成 {} 个分片实例，traceId={}",
                definition.getJobCode(), instances.size(), traceId);
        return instances.size();
    }

    private void updateNextTrigger(JobDefinition definition, LocalDateTime triggerTime) {
        LocalDateTime now = LocalDateTime.now();
        switch (definition.getTriggerType()) {
            case CRON -> definition.setNextTriggerTime(CronSupport.next(definition.getCron(), triggerTime));
            case FIX_DELAY -> definition.setNextTriggerTime(
                    now.plus(Duration.ofMillis(definition.getFixedDelayMs() == null ? 1000 : definition.getFixedDelayMs())));
            case ONCE -> {
                definition.setNextTriggerTime(null);
                definition.setStatus(0);
            }
            case MQ -> definition.setNextTriggerTime(null);
        }
    }

    /** 从当前时间重新排期，由 TriggerScanner 在触发时间已过期时调用 */
    @Transactional
    public void skipMissed(JobDefinition definition, LocalDateTime now) {
        switch (definition.getTriggerType()) {
            case CRON -> definition.setNextTriggerTime(CronSupport.next(definition.getCron(), now));
            case FIX_DELAY -> definition.setNextTriggerTime(
                    now.plus(Duration.ofMillis(definition.getFixedDelayMs() == null
                            ? 1000 : definition.getFixedDelayMs())));
            case ONCE -> {
                definition.setNextTriggerTime(null);
                definition.setStatus(0);
            }
            case MQ -> definition.setNextTriggerTime(null);
        }
        definitionRepository.save(definition);
    }

    /** 手动触发任务 */
    @Transactional
    public int triggerNow(String jobCode) {
        JobDefinition definition = definitionRepository.findByJobCode(jobCode)
                .orElseThrow(() -> new IllegalArgumentException("任务不存在: " + jobCode));
        return fire(definition, LocalDateTime.now(), null, null);
    }
}
