package com.john3.api.handler;

import com.john3.api.dto.ResultMessage;

/** 调度中心侧的结果处理器，MQ 消费者与本地事件总线共用 */
public interface ResultHandler {

    void onResult(ResultMessage message);
}
