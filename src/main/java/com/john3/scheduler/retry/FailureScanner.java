package com.john3.scheduler.retry;

import com.john3.common.entity.ExecutorRegistry;
import com.john3.common.entity.JobDefinition;
import com.john3.common.entity.JobInstance;
import com.john3.common.enums.ExecutorStatus;
import com.john3.common.enums.InstanceStatus;
import com.john3.common.repository.ExecutorRegistryRepository;
import com.john3.common.repository.JobDefinitionRepository;
import com.john3.common.repository.JobInstanceRepository;
import com.john3.scheduler.dispatch.DispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/** 超时处理 + 执行器故障摘除与待执行实例转移 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FailureScanner {

    private final JobInstanceRepository instanceRepository;
    private final JobDefinitionRepository definitionRepository;
    private final ExecutorRegistryRepository executorRegistryRepository;
    private final RetryService retryService;
    private final DispatchService dispatchService;

    @Value("${taskflow.executor.heartbeat-timeout-seconds:30}")
    private long heartbeatTimeoutSeconds;

    @Scheduled(fixedDelayString = "${taskflow.timeout.scan-interval-ms:5000}")
    public void detectTimeout() {
        LocalDateTime now = LocalDateTime.now();
        List<JobInstance> running = instanceRepository.findByStatusAndStartTimeBefore(
                InstanceStatus.RUNNING, now.minusSeconds(1));
        for (JobInstance instance : running) {
            JobDefinition definition = definitionRepository.findByJobCode(instance.getJobCode()).orElse(null);
            long timeout = definition == null || definition.getTimeoutMs() == null
                    ? 60_000L : definition.getTimeoutMs();
            if (instance.getStartTime() == null) continue;
            long elapsed = Duration.between(instance.getStartTime(), now).toMillis();
            if (elapsed > timeout) {
                retryService.handleFailure(instance, InstanceStatus.TIMEOUT,
                        "执行超过 " + timeout + "ms 未回传结果");
            }
        }
    }

    @Scheduled(fixedDelayString = "${taskflow.failover.scan-interval-ms:10000}")
    public void failover() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime threshold = now.minusSeconds(heartbeatTimeoutSeconds);
        List<ExecutorRegistry> dead = executorRegistryRepository
                .findByStatusAndLastHeartbeatBefore(ExecutorStatus.ONLINE, threshold);
        for (ExecutorRegistry executor : dead) {
            executor.setStatus(ExecutorStatus.OFFLINE);
            executorRegistryRepository.save(executor);
            log.warn("执行器 {} 心跳超时，已摘除", executor.getAddress());

            for (JobInstance instance : instanceRepository.findByExecutorAddressAndStatus(
                    executor.getAddress(), InstanceStatus.WAITING)) {
                redispatch(instance);
            }
        }

        // 兜底：没有绑定执行器且长时间未分发的 WAITING 实例
        instanceRepository.findByStatusAndTriggerTimeBefore(
                        InstanceStatus.WAITING, now.minusSeconds(10))
                .stream()
                .filter(instance -> instance.getExecutorAddress() == null)
                .forEach(this::redispatch);
    }

    private void redispatch(JobInstance instance) {
        JobDefinition definition = definitionRepository.findByJobCode(instance.getJobCode()).orElse(null);
        if (definition == null) return;
        instance.setExecutorAddress(null);
        instanceRepository.save(instance);
        dispatchService.dispatch(instance, definition);
        log.info("实例 {} 已转移到其他执行器", instance.getId());
    }
}
