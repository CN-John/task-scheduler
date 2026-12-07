package com.john3.executor.consumer;

import com.john3.api.dto.DispatchMessage;
import com.john3.api.dto.ExecuteResult;
import com.john3.api.dto.JobContext;
import com.john3.api.dto.ResultMessage;
import com.john3.api.handler.DispatchHandler;
import com.john3.api.message.ResultReporter;
import com.john3.common.enums.InstanceStatus;
import com.john3.common.idempotent.IdempotencyStore;
import com.john3.common.util.ShardingUtil;
import com.john3.executor.config.ExecutorProperties;
import com.john3.executor.governance.ExecutorCircuitBreaker;
import com.john3.executor.handler.JobHandler;
import com.john3.executor.handler.JobHandlerRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.Executor;

/** 消费任务消息、校验幂等、异步执行 Handler 并上报结果 */
@Slf4j
@Component
public class JobDispatchHandler implements DispatchHandler {

    private final JobHandlerRegistry handlerRegistry;
    private final ResultReporter resultReporter;
    private final IdempotencyStore idempotencyStore;
    private final ExecutorCircuitBreaker circuitBreaker;
    private final ExecutorProperties properties;
    private final Executor handlerExecutor;

    public JobDispatchHandler(JobHandlerRegistry handlerRegistry,
                              ResultReporter resultReporter,
                              IdempotencyStore idempotencyStore,
                              ExecutorCircuitBreaker circuitBreaker,
                              ExecutorProperties properties,
                              @Qualifier("jobHandlerExecutor") Executor handlerExecutor) {
        this.handlerRegistry = handlerRegistry;
        this.resultReporter = resultReporter;
        this.idempotencyStore = idempotencyStore;
        this.circuitBreaker = circuitBreaker;
        this.properties = properties;
        this.handlerExecutor = handlerExecutor;
    }

    @Override
    public void onDispatch(DispatchMessage message) {
        if (message.isBroadcast()
                && !ShardingUtil.owns(message.getExecutorIndex(), message.getExecutorCount(),
                        message.getShardingId(), message.getShardingTotal())) {
            return;
        }
        if (!circuitBreaker.allow(message.getExecutorGroup())) {
            log.warn("执行器分组 {} 熔断中，跳过实例 {}", message.getExecutorGroup(), message.getInstanceId());
            return;
        }
        // 重试复用同一个 instanceId，因此幂等 key 必须带上重试次数
        String idempotencyKey = "job:exec:" + message.getInstanceId() + ":r" + message.getRetryTimes();
        if (!idempotencyStore.acquire(idempotencyKey, Duration.ofHours(1))) {
            log.warn("实例 {} 重复消费，跳过", message.getInstanceId());
            return;
        }

        JobHandler handler = handlerRegistry.get(message.getHandler());
        JobContext context = new JobContext();
        context.setJobCode(message.getJobCode());
        context.setInstanceId(message.getInstanceId());
        context.setHandler(message.getHandler());
        context.setShardingId(message.getShardingId());
        context.setShardingTotal(message.getShardingTotal());
        context.setParams(message.getParams());
        context.setTraceId(message.getTraceId());
        context.setTriggerTime(message.getTriggerTime());
        context.setExecutorAddress(properties.getAddressWithPort());

        LocalDateTime startTime = LocalDateTime.now();
        report(message, InstanceStatus.RUNNING, null, null, startTime, null);

        handlerExecutor.execute(() -> {
            ExecuteResult result;
            try {
                result = handler.execute(context);
                if (result == null) result = ExecuteResult.fail("Handler 返回 null");
            } catch (Throwable e) {
                log.error("任务 {} 实例 {} 执行异常", message.getJobCode(), message.getInstanceId(), e);
                result = ExecuteResult.fail("EXEC_EXCEPTION", String.valueOf(e.getMessage()));
            }
            if (result.isSuccess()) {
                circuitBreaker.success(message.getExecutorGroup());
            } else {
                circuitBreaker.failure(message.getExecutorGroup());
            }
            report(message, result.isSuccess() ? InstanceStatus.SUCCESS : InstanceStatus.FAILED,
                    result.getMessage(), result.getOutput(), startTime, LocalDateTime.now());
        });
    }

    private void report(DispatchMessage message, InstanceStatus status, String error,
                        String output, LocalDateTime startTime, LocalDateTime endTime) {
        ResultMessage result = new ResultMessage();
        result.setInstanceId(message.getInstanceId());
        result.setStatus(status);
        result.setMessage(error);
        result.setOutput(output);
        result.setTraceId(message.getTraceId());
        result.setExecutorAddress(properties.getAddressWithPort());
        result.setStartTime(startTime);
        result.setEndTime(endTime);
        resultReporter.report(result);
    }
}
