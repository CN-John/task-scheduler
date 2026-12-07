package com.john3.common.entity;

import com.john3.common.enums.RouteStrategy;
import com.john3.common.enums.TriggerType;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 任务定义 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "job_definition", indexes = {
        @Index(name = "idx_job_def_trigger", columnList = "status,next_trigger_time")
})
public class JobDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_code", nullable = false, unique = true, length = 64)
    private String jobCode;

    @Column(name = "job_name", nullable = false, length = 128)
    private String jobName;

    @Column(name = "executor_group", nullable = false, length = 64)
    private String executorGroup;

    @Column(name = "executor_handler", nullable = false, length = 128)
    private String executorHandler;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 16)
    private TriggerType triggerType = TriggerType.CRON;

    @Column(length = 64)
    private String cron;

    @Column(name = "fixed_delay_ms")
    private Long fixedDelayMs;

    @Column(name = "sharding_total", nullable = false)
    private Integer shardingTotal = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "route_strategy", nullable = false, length = 32)
    private RouteStrategy routeStrategy = RouteStrategy.ROUND;

    @Column(name = "timeout_ms")
    private Long timeoutMs = 60_000L;

    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;

    @Column(name = "next_trigger_time")
    private LocalDateTime nextTriggerTime;

    /** 传给 Handler 的静态参数，JSON 或普通字符串 */
    @Column(length = 2000)
    private String params;

    /** 0 禁用 / 1 启用 */
    @Column(nullable = false)
    private Integer status = 1;

    /** 创建人 username；新建时由管理台自动写入，用于数据范围过滤 */
    @Column(name = "create_by", length = 64)
    private String createBy;

    @Column(name = "create_time", updatable = false)
    private LocalDateTime createTime;

    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createTime == null) createTime = now;
        if (updateTime == null) updateTime = now;
        if (shardingTotal == null || shardingTotal < 1) shardingTotal = 1;
        if (routeStrategy == null) routeStrategy = RouteStrategy.ROUND;
        if (triggerType == null) triggerType = TriggerType.CRON;
        if (retryCount == null) retryCount = 0;
        if (timeoutMs == null) timeoutMs = 60_000L;
        if (status == null) status = 1;
    }

    @PreUpdate
    public void preUpdate() {
        updateTime = LocalDateTime.now();
    }
}
