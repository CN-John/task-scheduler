package com.john3.console.controller;

import com.john3.api.dto.ApiResponse;
import com.john3.api.service.SchedulerControlService;
import com.john3.api.service.SchedulerQueryService;
import com.john3.common.entity.JobInstance;
import com.john3.common.enums.InstanceStatus;
import com.john3.common.repository.JobInstanceRepository;
import com.john3.console.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/instances")
@RequiredArgsConstructor
public class InstanceController {

    private final SchedulerQueryService queryService;
    private final SchedulerControlService controlService;
    private final JobInstanceRepository instanceRepository;
    private final CurrentUser currentUser;

    @GetMapping
    public ApiResponse<?> list(@RequestParam(required = false) String jobCode,
                               @RequestParam(required = false) InstanceStatus status,
                               @RequestParam(required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
                               @RequestParam(defaultValue = "100") int limit) {
        Set<String> visibleJobCodes = queryService.listJobs().stream()
                .filter(job -> currentUser.canSee(job.getCreateBy()))
                .map(job -> job.getJobCode())
                .collect(Collectors.toSet());
        if (jobCode != null && !jobCode.isBlank() && !visibleJobCodes.contains(jobCode)) {
            return ApiResponse.ok(List.of());
        }
        List<JobInstance> instances = queryService.listInstances(jobCode, status, from, limit).stream()
                .filter(instance -> visibleJobCodes.contains(instance.getJobCode()))
                .toList();
        return ApiResponse.ok(instances);
    }

    @GetMapping("/{instanceId}/logs")
    public ApiResponse<?> logs(@PathVariable Long instanceId) {
        requireOwnerOfInstance(instanceId);
        return ApiResponse.ok(queryService.listLogs(instanceId));
    }

    @PostMapping("/{instanceId}/retry")
    public ApiResponse<?> retry(@PathVariable Long instanceId) {
        requireOwnerOfInstance(instanceId);
        controlService.retryInstance(instanceId);
        return ApiResponse.ok(null);
    }

    private void requireOwnerOfInstance(Long instanceId) {
        JobInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new IllegalArgumentException("实例不存在: " + instanceId));
        String jobCode = instance.getJobCode();
        String owner = queryService.getJob(jobCode)
                .map(job -> job.getCreateBy())
                .orElse(null);
        currentUser.requireOwner(owner);
    }
}
