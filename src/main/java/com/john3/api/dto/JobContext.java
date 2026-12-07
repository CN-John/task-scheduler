package com.john3.api.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/** 传给业务 Handler 的执行上下文 */
@Data
@NoArgsConstructor
public class JobContext implements Serializable {

    private String jobCode;
    private Long instanceId;
    private String handler;
    private Integer shardingId = 0;
    private Integer shardingTotal = 1;
    private Map<String, Object> params = Map.of();
    private String traceId;
    private LocalDateTime triggerTime;
    private String executorAddress;

    public String requiredParam(String key) {
        Object value = params.get(key);
        if (value == null) throw new IllegalArgumentException("缺少参数: " + key);
        return String.valueOf(value);
    }
}
