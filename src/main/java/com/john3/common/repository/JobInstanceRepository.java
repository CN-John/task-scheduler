package com.john3.common.repository;

import com.john3.common.entity.JobInstance;
import com.john3.common.enums.InstanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface JobInstanceRepository extends JpaRepository<JobInstance, Long> {

    boolean existsByJobCodeAndTriggerTimeAndShardingId(
            String jobCode, LocalDateTime triggerTime, Integer shardingId);

    List<JobInstance> findByStatus(InstanceStatus status);

    List<JobInstance> findByStatusAndTriggerTimeBefore(InstanceStatus status, LocalDateTime time);

    List<JobInstance> findByStatusAndStartTimeBefore(InstanceStatus status, LocalDateTime time);

    List<JobInstance> findByExecutorAddressAndStatus(String address, InstanceStatus status);

    List<JobInstance> findByJobCodeAndTriggerTime(String jobCode, LocalDateTime triggerTime);

    List<JobInstance> findByJobCodeOrderByTriggerTimeDesc(String jobCode);

    List<JobInstance> findByDagInstanceId(Long dagInstanceId);

    Optional<JobInstance> findByDagInstanceIdAndNodeCode(Long dagInstanceId, String nodeCode);
}
