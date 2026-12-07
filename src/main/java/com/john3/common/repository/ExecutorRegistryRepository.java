package com.john3.common.repository;

import com.john3.common.entity.ExecutorRegistry;
import com.john3.common.enums.ExecutorStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ExecutorRegistryRepository extends JpaRepository<ExecutorRegistry, Long> {

    Optional<ExecutorRegistry> findByExecutorGroupAndAddress(String executorGroup, String address);

    List<ExecutorRegistry> findByExecutorGroupAndStatus(String executorGroup, ExecutorStatus status);

    List<ExecutorRegistry> findByStatusAndLastHeartbeatBefore(ExecutorStatus status, LocalDateTime time);
}
