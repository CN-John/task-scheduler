package com.john3.common.entity;

import com.john3.common.enums.DagStatus;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** DAG 工作流实例 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "dag_instance")
public class DagInstance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dag_code", nullable = false, length = 64)
    private String dagCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DagStatus status = DagStatus.RUNNING;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    @PrePersist
    public void prePersist() {
        if (status == null) status = DagStatus.RUNNING;
        if (startTime == null) startTime = LocalDateTime.now();
    }
}
