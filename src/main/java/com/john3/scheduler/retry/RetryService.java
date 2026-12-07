package com.john3.scheduler.retry;

import com.john3.common.entity.JobDefinition;
import com.john3.common.entity.JobInstance;
import com.john3.common.entity.JobLog;
import com.john3.common.enums.InstanceStatus;
import com.john3.common.repository.JobDefinitionRepository;
import com.john3.common.repository.JobInstanceRepository;
import com.john3.common.repository.JobLogRepository;
import com.john3.scheduler.dispatch.DispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 失败重试与超时重试的统一入口 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RetryService {

    private final JobInstanceRepository instanceRepository;
    private final JobDefinitionRepository definitionRepository;
    private final JobLogRepository logRepository;
    private final DispatchService dispatchService;

    @Transactional
    public void handleFailure(JobInstance instance, InstanceStatus failureStatus, String message) {
        instance.setStatus(failureStatus);
        instance.setErrorMessage(message);
        instance.setEndTime(java.time.LocalDateTime.now());
        instanceRepository.save(instance);
        writeLog(instance, failureStatus + ": " + message);

        JobDefinition definition = definitionRepository.findByJobCode(instance.getJobCode()).orElse(null);
        int maxRetry = definition == null ? 0 : definition.getRetryCount();
        if (definition == null || instance.getRetryTimes() >= maxRetry) {
            log.warn("实例 {} 最终失败（{}），重试已耗尽", instance.getId(), message);
            return;
        }

        instance.setRetryTimes(instance.getRetryTimes() + 1);
        instance.setStatus(InstanceStatus.WAITING);
        instance.setStartTime(null);
        instance.setEndTime(null);
        instance.setErrorMessage(null);
        instanceRepository.save(instance);
        dispatchService.retry(instance, definition);
        log.info("实例 {} 第 {}/{} 次重试已投递，延时 {}", instance.getId(),
                instance.getRetryTimes(), maxRetry, DispatchService.retryDelay(instance.getRetryTimes()));
    }

    private void writeLog(JobInstance instance, String content) {
        JobLog entry = new JobLog();
        entry.setInstanceId(instance.getId());
        entry.setTraceId(instance.getTraceId());
        entry.setLogContent(content.length() > 4000 ? content.substring(0, 4000) : content);
        logRepository.save(entry);
    }
}
