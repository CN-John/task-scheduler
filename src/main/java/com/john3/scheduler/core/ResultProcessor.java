package com.john3.scheduler.core;

import com.john3.api.dto.ResultMessage;
import com.john3.api.handler.ResultHandler;
import com.john3.common.entity.JobInstance;
import com.john3.common.entity.JobLog;
import com.john3.common.enums.InstanceStatus;
import com.john3.common.repository.JobInstanceRepository;
import com.john3.common.repository.JobLogRepository;
import com.john3.coordinator.flow.DagFlowService;
import com.john3.scheduler.retry.RetryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 消费执行结果：状态流转、日志、重试、DAG 推进 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResultProcessor implements ResultHandler {

    private final JobInstanceRepository instanceRepository;
    private final JobLogRepository logRepository;
    private final RetryService retryService;
    private final DagFlowService dagFlowService;

    @Override
    @Transactional
    public void onResult(ResultMessage message) {
        JobInstance instance = instanceRepository.findById(message.getInstanceId()).orElse(null);
        if (instance == null) {
            log.warn("结果消息对应的实例不存在: {}", message.getInstanceId());
            return;
        }
        InstanceStatus target = message.getStatus();
        if (!InstanceStatus.canTransit(instance.getStatus(), target)) {
            log.warn("实例 {} 状态非法流转 {} -> {}，忽略", instance.getId(), instance.getStatus(), target);
            return;
        }

        instance.setStatus(target);
        instance.setExecutorAddress(message.getExecutorAddress());
        if (message.getStartTime() != null) instance.setStartTime(message.getStartTime());
        if (message.getEndTime() != null) instance.setEndTime(message.getEndTime());
        if (target == InstanceStatus.RUNNING) {
            instance.setErrorMessage(null);
        } else if (target == InstanceStatus.FAILED || target == InstanceStatus.TIMEOUT) {
            instance.setErrorMessage(message.getMessage());
        }
        instanceRepository.save(instance);
        saveLog(instance, message);

        if (target == InstanceStatus.RUNNING) return;

        if (target == InstanceStatus.FAILED || target == InstanceStatus.TIMEOUT) {
            retryService.handleFailure(instance, target, message.getMessage());
            if (instance.getStatus() != target) {
                // 已进入重试等待态，本次不推进 DAG
                return;
            }
        }

        checkAggregate(instance);
        if (instance.getDagInstanceId() != null) {
            dagFlowService.onNodeResult(instance);
        }
    }

    private void checkAggregate(JobInstance instance) {
        var shards = instanceRepository.findByJobCodeAndTriggerTime(
                instance.getJobCode(), instance.getTriggerTime());
        boolean allTerminal = shards.stream().allMatch(shard -> shard.getStatus().isTerminal());
        if (allTerminal) {
            boolean allSuccess = shards.stream().allMatch(shard -> shard.getStatus() == InstanceStatus.SUCCESS);
            log.info("任务 {} 在 {} 的分片聚合结果: {}（{} 个分片）", instance.getJobCode(),
                    instance.getTriggerTime(), allSuccess ? "SUCCESS" : "FAILED", shards.size());
        }
    }

    private void saveLog(JobInstance instance, ResultMessage message) {
        JobLog logEntry = new JobLog();
        logEntry.setInstanceId(instance.getId());
        logEntry.setTraceId(message.getTraceId());
        String content = String.format("status=%s, executor=%s, message=%s, output=%s",
                message.getStatus(), message.getExecutorAddress(),
                message.getMessage(), message.getOutput());
        logEntry.setLogContent(content.length() > 4000 ? content.substring(0, 4000) : content);
        logRepository.save(logEntry);
    }
}
