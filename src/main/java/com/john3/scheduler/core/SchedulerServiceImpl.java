package com.john3.scheduler.core;

import com.john3.api.service.SchedulerControlService;
import com.john3.api.service.SchedulerQueryService;
import com.john3.common.entity.JobDefinition;
import com.john3.common.entity.JobInstance;
import com.john3.common.entity.JobLog;
import com.john3.common.enums.InstanceStatus;
import com.john3.common.repository.ExecutorRegistryRepository;
import com.john3.common.repository.JobDefinitionRepository;
import com.john3.common.repository.JobInstanceRepository;
import com.john3.common.repository.JobLogRepository;
import com.john3.common.util.CronSupport;
import com.john3.scheduler.retry.RetryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SchedulerServiceImpl implements SchedulerQueryService, SchedulerControlService {

    private final JobDefinitionRepository definitionRepository;
    private final JobInstanceRepository instanceRepository;
    private final JobLogRepository logRepository;
    private final ExecutorRegistryRepository executorRegistryRepository;
    private final InstanceService instanceService;
    private final RetryService retryService;

    @Override
    public List<JobDefinition> listJobs() {
        return definitionRepository.findAll();
    }

    @Override
    public Optional<JobDefinition> getJob(String jobCode) {
        return definitionRepository.findByJobCode(jobCode);
    }

    @Override
    public List<JobInstance> listInstances(String jobCode, InstanceStatus status,
                                           LocalDateTime from, int limit) {
        List<JobInstance> source = (jobCode == null || jobCode.isBlank())
                ? instanceRepository.findAll(PageRequest.of(0, Math.max(limit, 1000))).getContent()
                : instanceRepository.findByJobCodeOrderByTriggerTimeDesc(jobCode);
        return source.stream()
                .filter(item -> status == null || item.getStatus() == status)
                .filter(item -> from == null || (item.getTriggerTime() != null && !item.getTriggerTime().isBefore(from)))
                .sorted(Comparator.comparing(JobInstance::getTriggerTime,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(limit)
                .toList();
    }

    @Override
    public List<JobLog> listLogs(Long instanceId) {
        return logRepository.findByInstanceIdOrderByLogTimeAsc(instanceId);
    }

    @Override
    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("jobCount", definitionRepository.count());
        result.put("enabledJobCount", definitionRepository.findAll().stream()
                .filter(job -> Integer.valueOf(1).equals(job.getStatus())).count());
        result.put("executorCount", executorRegistryRepository.count());
        Map<String, Long> instanceStatus = new LinkedHashMap<>();
        for (InstanceStatus status : InstanceStatus.values()) {
            instanceStatus.put(status.name(), 0L);
        }
        instanceRepository.findAll().forEach(item ->
                instanceStatus.merge(item.getStatus().name(), 1L, Long::sum));
        result.put("instanceStatus", instanceStatus);
        return result;
    }

    @Override
    @Transactional
    public JobDefinition saveJob(JobDefinition definition) {
        if (definition.getTriggerType() == null) {
            throw new IllegalArgumentException("triggerType 不能为空");
        }
        if (definition.getTriggerType() == com.john3.common.enums.TriggerType.CRON
                && !CronSupport.valid(definition.getCron())) {
            throw new IllegalArgumentException("Cron 表达式不合法: " + definition.getCron());
        }
        if (definition.getShardingTotal() == null || definition.getShardingTotal() < 1) {
            throw new IllegalArgumentException("shardingTotal 必须大于 0");
        }
        JobDefinition existing = definition.getJobCode() == null ? null
                : definitionRepository.findByJobCode(definition.getJobCode()).orElse(null);
        if (existing != null && !Objects.equals(existing.getId(), definition.getId())) {
            throw new IllegalArgumentException("任务编码已存在: " + definition.getJobCode());
        }
        if (existing != null) {
            definition.setId(existing.getId());
            definition.setCreateTime(existing.getCreateTime());
        }
        if (Integer.valueOf(1).equals(definition.getStatus()) && definition.getNextTriggerTime() == null
                && definition.getTriggerType() == com.john3.common.enums.TriggerType.CRON) {
            definition.setNextTriggerTime(CronSupport.next(definition.getCron(), LocalDateTime.now()));
        }
        return definitionRepository.save(definition);
    }

    @Override
    @Transactional
    public void enableJob(String jobCode, boolean enabled) {
        JobDefinition definition = definitionRepository.findByJobCode(jobCode)
                .orElseThrow(() -> new IllegalArgumentException("任务不存在: " + jobCode));
        definition.setStatus(enabled ? 1 : 0);
        if (enabled && definition.getNextTriggerTime() == null
                && definition.getTriggerType() == com.john3.common.enums.TriggerType.CRON) {
            definition.setNextTriggerTime(CronSupport.next(definition.getCron(), LocalDateTime.now()));
        }
        definitionRepository.save(definition);
    }

    @Override
    @Transactional
    public void deleteJob(String jobCode) {
        JobDefinition definition = definitionRepository.findByJobCode(jobCode)
                .orElseThrow(() -> new IllegalArgumentException("任务不存在: " + jobCode));
        definitionRepository.delete(definition);
    }

    @Override
    public int triggerNow(String jobCode) {
        return instanceService.triggerNow(jobCode);
    }

    @Override
    public void retryInstance(Long instanceId) {
        JobInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new IllegalArgumentException("实例不存在: " + instanceId));
        if (!instance.getStatus().isTerminal()) {
            throw new IllegalStateException("只有终态实例可以手动重试");
        }
        retryService.handleFailure(instance, InstanceStatus.FAILED, "手动重试");
    }
}
