package com.john3.common.enums;

/** 前置节点失败时的处理策略 */
public enum FailStrategy {
    /** 终止整个工作流 */
    TERMINATE,
    /** 跳过受影响的下游节点 */
    SKIP,
    /** 执行补偿任务后继续 */
    COMPENSATE
}
