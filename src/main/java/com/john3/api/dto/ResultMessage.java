package com.john3.api.dto;

import com.john3.common.enums.InstanceStatus;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 执行器 -> 调度中心 的结果消息 */
@Data
@NoArgsConstructor
public class ResultMessage implements Serializable {

    private Long instanceId;
    private InstanceStatus status;
    private String message;
    private String output;
    private String errorCode;
    private String traceId;
    private String executorAddress;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
}
