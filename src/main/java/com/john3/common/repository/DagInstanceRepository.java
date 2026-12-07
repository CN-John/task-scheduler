package com.john3.common.repository;

import com.john3.common.entity.DagInstance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DagInstanceRepository extends JpaRepository<DagInstance, Long> {
    List<DagInstance> findByDagCode(String dagCode);
}
