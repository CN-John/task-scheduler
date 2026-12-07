package com.john3.common.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** DAG 工作流定义 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "dag_definition")
public class DagDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dag_code", nullable = false, unique = true, length = 64)
    private String dagCode;

    @Column(name = "dag_name", nullable = false, length = 128)
    private String dagName;

    @Column(length = 500)
    private String description;

    /** 0 禁用 / 1 启用 */
    @Column(nullable = false)
    private Integer status = 1;

    /** 创建人 username；新建时由管理台自动写入，用于数据范围过滤 */
    @Column(name = "create_by", length = 64)
    private String createBy;

    @Column(name = "create_time", updatable = false)
    private LocalDateTime createTime;

    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createTime == null) createTime = now;
        if (updateTime == null) updateTime = now;
        if (status == null) status = 1;
    }

    @PreUpdate
    public void preUpdate() {
        updateTime = LocalDateTime.now();
    }
}
