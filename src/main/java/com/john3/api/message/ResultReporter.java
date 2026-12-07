package com.john3.api.message;

import com.john3.api.dto.ResultMessage;

/** 执行器结果上报通道，屏蔽本地事件总线与 RocketMQ 的差异 */
public interface ResultReporter {

    void report(ResultMessage message);
}
