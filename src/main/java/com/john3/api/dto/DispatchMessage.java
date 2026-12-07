package com.john3.api.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/** 调度中心 -> 执行器 的任务分发消息 */
@Data
@NoArgsConstructor
public class DispatchMessage implements Serializable {

    private Long instanceId;
    private String jobCode;
    private String executorGroup;
    /** 目标执行器地址 ip:port，轮询/一致性哈希路由时写入实例 */
    private String executorAddress;
    private String handler;
    private Integer shardingId = 0;
    private Integer shardingTotal = 1;
    private Map<String, Object> params = Map.of();
    private String traceId;
    private LocalDateTime triggerTime;
    private boolean broadcast;
    /** 广播时执行器的组内序号，用于确定认领哪些分片 */
    private int executorIndex;
    private int executorCount;
    private int retryTimes;
}
