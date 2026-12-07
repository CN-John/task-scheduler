package com.john3.api.handler;

import com.john3.api.dto.DispatchMessage;

/** 执行器侧的任务分发处理器 */
public interface DispatchHandler {

    void onDispatch(DispatchMessage message);
}
