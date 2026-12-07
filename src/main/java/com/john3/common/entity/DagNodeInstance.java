package com.john3.common.entity;

import com.john3.common.enums.InstanceStatus;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** DAG 节点运行实例 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "dag_node_instance", uniqueConstraints = @UniqueConstraint(name = "uk_dag_node_instance",
        columnNames = {"dag_instance_id", "node_code"}))
public class DagNodeInstance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dag_instance_id", nullable = false)
    private Long dagInstanceId;

    @Column(name = "dag_code", nullable = false, length = 64)
    private String dagCode;

    @Column(name = "node_code", nullable = false, length = 64)
    private String nodeCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InstanceStatus status = InstanceStatus.WAITING;

    @Column(name = "job_instance_id")
    private Long jobInstanceId;

    @Column(length = 1000)
    private String message;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @PrePersist
    public void prePersist() {
        if (status == null) status = InstanceStatus.WAITING;
    }
}
