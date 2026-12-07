package com.john3.common.repository;

import com.john3.common.entity.JobLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface JobLogRepository extends JpaRepository<JobLog, Long> {

    List<JobLog> findByInstanceIdOrderByLogTimeAsc(Long instanceId);

    @Modifying
    @Query("delete from JobLog l where l.logTime < :before")
    int deleteByLogTimeBefore(@Param("before") LocalDateTime before);
}
