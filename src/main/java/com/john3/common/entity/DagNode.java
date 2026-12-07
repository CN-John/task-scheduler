package com.john3.common.entity;

import com.john3.common.enums.DagNodeType;
import com.john3.common.enums.FailStrategy;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

/** DAG 节点定义 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "dag_node", uniqueConstraints = @UniqueConstraint(name = "uk_dag_node",
        columnNames = {"dag_code", "node_code"}))
public class DagNode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dag_code", nullable = false, length = 64)
    private String dagCode;

    @Column(name = "node_code", nullable = false, length = 64)
    private String nodeCode;

    @Column(name = "job_code", length = 64)
    private String jobCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "node_type", nullable = false, length = 16)
    private DagNodeType nodeType = DagNodeType.TASK;

    @Enumerated(EnumType.STRING)
    @Column(name = "fail_strategy", length = 16)
    private FailStrategy failStrategy = FailStrategy.TERMINATE;

    /** 出边条件表达式，SpEL，如 #result == 'SUCCESS' */
    @Column(name = "condition_expr", length = 500)
    private String conditionExpr;

    /** DAG 设计器中的节点坐标 */
    @Column(name = "pos_x")
    private Integer posX = 0;

    @Column(name = "pos_y")
    private Integer posY = 0;

    @PrePersist
    public void prePersist() {
        if (nodeType == null) nodeType = DagNodeType.TASK;
        if (failStrategy == null) failStrategy = FailStrategy.TERMINATE;
    }
}
