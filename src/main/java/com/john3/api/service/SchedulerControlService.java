package com.john3.api.service;

import com.john3.common.entity.JobDefinition;

/** 调度中心控制服务 */
public interface SchedulerControlService {

    JobDefinition saveJob(JobDefinition definition);

    void enableJob(String jobCode, boolean enabled);

    void deleteJob(String jobCode);

    /** 手动触发一次，返回本次生成的分片实例数 */
    int triggerNow(String jobCode);

    /** 手动重试某个失败实例 */
    void retryInstance(Long instanceId);
}
