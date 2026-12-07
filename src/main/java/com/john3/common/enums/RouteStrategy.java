package com.john3.common.enums;

/** 任务分发路由策略 */
public enum RouteStrategy {
    /** 轮询选择一个在线执行器 */
    ROUND,
    /** 按 jobCode 一致性哈希固定到某节点 */
    CONSISTENT_HASH,
    /** 广播到所有在线执行器，由执行器按分片号认领 */
    BROADCAST
}
