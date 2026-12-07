package com.john3.common.repository;

import com.john3.common.entity.DagDefinition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DagDefinitionRepository extends JpaRepository<DagDefinition, Long> {
    Optional<DagDefinition> findByDagCode(String dagCode);
    boolean existsByDagCode(String dagCode);
}
