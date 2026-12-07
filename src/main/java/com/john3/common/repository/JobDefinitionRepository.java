package com.john3.common.repository;

import com.john3.common.entity.JobDefinition;
import com.john3.common.enums.TriggerType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface JobDefinitionRepository extends JpaRepository<JobDefinition, Long> {

    Optional<JobDefinition> findByJobCode(String jobCode);

    boolean existsByJobCode(String jobCode);

    List<JobDefinition> findByStatusAndNextTriggerTimeLessThanEqual(
            Integer status, LocalDateTime time, Pageable pageable);

    List<JobDefinition> findByTriggerTypeAndStatus(TriggerType triggerType, Integer status);
}
