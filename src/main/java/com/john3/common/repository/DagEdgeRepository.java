package com.john3.common.repository;

import com.john3.common.entity.DagEdge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DagEdgeRepository extends JpaRepository<DagEdge, Long> {
    List<DagEdge> findByDagCode(String dagCode);
    void deleteByDagCode(String dagCode);
}
