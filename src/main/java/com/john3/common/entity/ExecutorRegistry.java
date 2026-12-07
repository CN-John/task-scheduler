package com.john3.common.entity;

import com.john3.common.enums.ExecutorStatus;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 执行器注册表 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "executor_registry", uniqueConstraints = @UniqueConstraint(name = "uk_executor",
        columnNames = {"executor_group", "address"}))
public class ExecutorRegistry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "executor_group", nullable = false, length = 64)
    private String executorGroup;

    @Column(nullable = false, length = 128)
    private String address;

    @Column(name = "last_heartbeat")
    private LocalDateTime lastHeartbeat;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ExecutorStatus status = ExecutorStatus.ONLINE;
}
