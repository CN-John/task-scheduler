package com.john3.scheduler.message;

import com.john3.api.dto.DispatchMessage;
import com.john3.api.dto.ResultMessage;
import com.john3.api.event.DispatchEvent;
import com.john3.api.event.ResultEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/** 本地模式：用 Spring 事件 + TaskScheduler 模拟 MQ，单机即可跑通全链路 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "taskflow.mq", name = "type", havingValue = "local", matchIfMissing = true)
public class LocalEventGateway implements TaskMessageGateway {

    private final ApplicationEventPublisher publisher;
    private final TaskScheduler taskScheduler;

    @Override
    public void sendDispatch(DispatchMessage message) {
        publisher.publishEvent(new DispatchEvent(this, message));
    }

    @Override
    public void sendResult(ResultMessage message) {
        publisher.publishEvent(new ResultEvent(this, message));
    }

    @Override
    public void sendRetry(DispatchMessage message, Duration delay) {
        taskScheduler.schedule(() -> sendDispatch(message), Instant.now().plus(delay));
    }
}
