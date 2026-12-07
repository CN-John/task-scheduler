package com.john3.api.service;

import com.john3.common.entity.JobDefinition;
import com.john3.common.entity.JobInstance;
import com.john3.common.entity.JobLog;
import com.john3.common.enums.InstanceStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 调度中心查询服务，可由 Dubbo 暴露给管理台 */
public interface SchedulerQueryService {

    List<JobDefinition> listJobs();

    Optional<JobDefinition> getJob(String jobCode);

    List<JobInstance> listInstances(String jobCode, InstanceStatus status,
                                    LocalDateTime from, int limit);

    List<JobLog> listLogs(Long instanceId);

    Map<String, Object> overview();
}
