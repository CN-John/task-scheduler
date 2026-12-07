package com.john3.common.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 执行日志 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "job_log", indexes = @Index(name = "idx_job_log_instance", columnList = "instance_id"))
public class JobLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "instance_id")
    private Long instanceId;

    @Column(name = "log_content", length = 4000)
    private String logContent;

    @Column(name = "log_time")
    private LocalDateTime logTime;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    @PrePersist
    public void prePersist() {
        if (logTime == null) logTime = LocalDateTime.now();
    }
}
