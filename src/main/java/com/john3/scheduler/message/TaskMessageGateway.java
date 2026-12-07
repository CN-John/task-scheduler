package com.john3.scheduler.message;

import com.john3.api.dto.DispatchMessage;
import com.john3.api.dto.ResultMessage;

import java.time.Duration;

/** 任务消息网关：本地事件总线与 RocketMQ 共用同一接口 */
public interface TaskMessageGateway {

    void sendDispatch(DispatchMessage message);

    void sendResult(ResultMessage message);

    /** 带延时的重试消息 */
    void sendRetry(DispatchMessage message, Duration delay);
}
