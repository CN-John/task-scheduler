package com.john3.common.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

/** DAG 边定义 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "dag_edge", uniqueConstraints = @UniqueConstraint(name = "uk_dag_edge",
        columnNames = {"dag_code", "from_node", "to_node"}))
public class DagEdge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dag_code", nullable = false, length = 64)
    private String dagCode;

    @Column(name = "from_node", nullable = false, length = 64)
    private String fromNode;

    @Column(name = "to_node", nullable = false, length = 64)
    private String toNode;

    /** 可选条件表达式，SpEL */
    @Column(name = "condition_expr", length = 500)
    private String conditionExpr;
}
