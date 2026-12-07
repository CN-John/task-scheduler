package com.john3.common.repository;

import com.john3.common.entity.DagNode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DagNodeRepository extends JpaRepository<DagNode, Long> {
    List<DagNode> findByDagCode(String dagCode);
    Optional<DagNode> findByDagCodeAndNodeCode(String dagCode, String nodeCode);
    void deleteByDagCode(String dagCode);
}
