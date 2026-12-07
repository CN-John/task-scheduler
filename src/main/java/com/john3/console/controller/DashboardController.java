package com.john3.console.controller;

import com.john3.api.dto.ApiResponse;
import com.john3.api.service.SchedulerQueryService;
import com.john3.common.entity.ExecutorRegistry;
import com.john3.common.entity.JobDefinition;
import com.john3.common.enums.InstanceStatus;
import com.john3.common.repository.ExecutorRegistryRepository;
import com.john3.common.repository.JobInstanceRepository;
import com.john3.console.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DashboardController {

    private final SchedulerQueryService queryService;
    private final ExecutorRegistryRepository executorRegistryRepository;
    private final JobInstanceRepository instanceRepository;
    private final CurrentUser currentUser;

    @GetMapping("/dashboard/overview")
    public ApiResponse<?> overview() {
        if (currentUser.isAdmin()) {
            return ApiResponse.ok(queryService.overview());
        }
        List<JobDefinition> mine = queryService.listJobs().stream()
                .filter(job -> currentUser.canSee(job.getCreateBy()))
                .toList();
        Set<String> jobCodes = mine.stream()
                .map(JobDefinition::getJobCode)
                .collect(Collectors.toSet());
        Map<String, Long> instanceStatus = new LinkedHashMap<>();
        for (InstanceStatus status : InstanceStatus.values()) {
            instanceStatus.put(status.name(), 0L);
        }
        instanceRepository.findAll().stream()
                .filter(instance -> jobCodes.contains(instance.getJobCode()))
                .forEach(instance -> instanceStatus.merge(instance.getStatus().name(), 1L, Long::sum));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("jobCount", mine.size());
        result.put("enabledJobCount", mine.stream()
                .filter(job -> Integer.valueOf(1).equals(job.getStatus())).count());
        // 执行器是集群共享资源，不属于个人，仍展示全局数量
        result.put("executorCount", executorRegistryRepository.count());
        result.put("instanceStatus", instanceStatus);
        return ApiResponse.ok(result);
    }

    @GetMapping("/executors")
    public ApiResponse<?> executors() {
        List<ExecutorRegistry> executors = executorRegistryRepository.findAll();
        return ApiResponse.ok(executors);
    }
}
