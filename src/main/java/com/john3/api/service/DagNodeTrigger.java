package com.john3.api.service;

import java.time.LocalDateTime;

/** 编排器触发任务节点的通道，由调度中心实现 */
public interface DagNodeTrigger {

    /** 触发任务，返回生成的分片实例数 */
    int trigger(String jobCode, Long dagInstanceId, String nodeCode, LocalDateTime triggerTime);
}
