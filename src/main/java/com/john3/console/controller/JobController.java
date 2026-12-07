package com.john3.console.controller;

import com.john3.api.dto.ApiResponse;
import com.john3.api.service.SchedulerControlService;
import com.john3.api.service.SchedulerQueryService;
import com.john3.common.entity.JobDefinition;
import com.john3.console.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

    private final SchedulerQueryService queryService;
    private final SchedulerControlService controlService;
    private final CurrentUser currentUser;

    /** 管理员看全部；普通用户只看自己创建的任务 */
    @GetMapping
    public ApiResponse<?> list() {
        List<JobDefinition> jobs = queryService.listJobs().stream()
                .filter(job -> currentUser.canSee(job.getCreateBy()))
                .toList();
        return ApiResponse.ok(jobs);
    }

    @GetMapping("/{jobCode}")
    public ApiResponse<?> get(@PathVariable String jobCode) {
        JobDefinition job = queryService.getJob(jobCode)
                .orElseThrow(() -> new IllegalArgumentException("任务不存在: " + jobCode));
        currentUser.requireOwner(job.getCreateBy());
        return ApiResponse.ok(job);
    }

    /** 新建时写入当前用户为创建人；编辑时校验归属并禁止篡改 createBy */
    @PostMapping
    public ApiResponse<?> save(@RequestBody JobDefinition definition) {
        JobDefinition existing = definition.getJobCode() == null ? null
                : queryService.getJob(definition.getJobCode()).orElse(null);
        if (existing == null) {
            definition.setCreateBy(currentUser.requireUsername());
        } else {
            currentUser.requireOwner(existing.getCreateBy());
            // 归属不可转移：以库里的创建人为准，忽略前端传入的值
            definition.setCreateBy(existing.getCreateBy());
        }
        return ApiResponse.ok(controlService.saveJob(definition));
    }

    @PutMapping("/{jobCode}/status")
    public ApiResponse<?> enable(@PathVariable String jobCode, @RequestParam boolean enabled) {
        requireOwnerOfJob(jobCode);
        controlService.enableJob(jobCode, enabled);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{jobCode}")
    public ApiResponse<?> delete(@PathVariable String jobCode) {
        requireOwnerOfJob(jobCode);
        controlService.deleteJob(jobCode);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{jobCode}/trigger")
    public ApiResponse<?> trigger(@PathVariable String jobCode) {
        requireOwnerOfJob(jobCode);
        return ApiResponse.ok(controlService.triggerNow(jobCode));
    }

    private void requireOwnerOfJob(String jobCode) {
        JobDefinition job = queryService.getJob(jobCode)
                .orElseThrow(() -> new IllegalArgumentException("任务不存在: " + jobCode));
        currentUser.requireOwner(job.getCreateBy());
    }
}
