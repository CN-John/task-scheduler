package com.john3.common.enums;

import java.util.Set;

/** 任务实例状态机：WAITING -> RUNNING -> SUCCESS / FAILED / TIMEOUT */
public enum InstanceStatus {
    WAITING,
    RUNNING,
    SUCCESS,
    FAILED,
    TIMEOUT,
    /** DAG 节点被策略跳过 */
    SKIPPED;

    private static final Set<InstanceStatus> TERMINAL = Set.of(SUCCESS, FAILED, TIMEOUT, SKIPPED);

    public boolean isTerminal() {
        return TERMINAL.contains(this);
    }

    /** 只允许单向流转，禁止从终态回退 */
    public static boolean canTransit(InstanceStatus from, InstanceStatus to) {
        if (from == null || to == null || from == to) {
            return false;
        }
        if (from.isTerminal()) {
            return false;
        }
        return switch (from) {
            case WAITING -> to == RUNNING || to == SUCCESS || to == FAILED || to == TIMEOUT;
            case RUNNING -> to == SUCCESS || to == FAILED || to == TIMEOUT;
            default -> false;
        };
    }
}
