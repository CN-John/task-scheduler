package com.john3.common.entity;

import com.john3.common.enums.InstanceStatus;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 每次触发、每个分片对应一条实例 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "job_instance",
        uniqueConstraints = @UniqueConstraint(name = "uk_job_instance",
                columnNames = {"job_code", "trigger_time", "sharding_id"}),
        indexes = @Index(name = "idx_job_instance_status", columnList = "status,trigger_time"))
public class JobInstance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_code", nullable = false, length = 64)
    private String jobCode;

    @Column(name = "trigger_time", nullable = false)
    private LocalDateTime triggerTime;

    @Column(name = "sharding_id", nullable = false)
    private Integer shardingId = 0;

    @Column(name = "sharding_total", nullable = false)
    private Integer shardingTotal = 1;

    @Column(name = "executor_address", length = 128)
    private String executorAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InstanceStatus status = InstanceStatus.WAITING;

    @Column(name = "retry_times", nullable = false)
    private Integer retryTimes = 0;

    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    @Column(name = "dag_instance_id")
    private Long dagInstanceId;

    @Column(name = "node_code", length = 64)
    private String nodeCode;

    @PrePersist
    public void prePersist() {
        if (status == null) status = InstanceStatus.WAITING;
        if (retryTimes == null) retryTimes = 0;
        if (shardingId == null) shardingId = 0;
        if (shardingTotal == null) shardingTotal = 1;
        if (triggerTime == null) triggerTime = LocalDateTime.now();
    }
}
