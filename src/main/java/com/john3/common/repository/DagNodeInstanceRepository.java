package com.john3.common.repository;

import com.john3.common.entity.DagNodeInstance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DagNodeInstanceRepository extends JpaRepository<DagNodeInstance, Long> {
    List<DagNodeInstance> findByDagInstanceId(Long dagInstanceId);
    Optional<DagNodeInstance> findByDagInstanceIdAndNodeCode(Long dagInstanceId, String nodeCode);
}
