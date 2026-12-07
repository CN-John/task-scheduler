package com.john3.executor.handler;

import com.john3.api.dto.ExecuteResult;
import com.john3.api.dto.JobContext;

/** 业务方实现该接口即可接入调度系统 */
public interface JobHandler {

    ExecuteResult execute(JobContext context) throws Exception;

    /** 默认使用 Spring Bean 名称作为 handler 标识 */
    default String handlerName() {
        return getClass().getSimpleName();
    }
}
