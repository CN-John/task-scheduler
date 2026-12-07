package com.john3.scheduler.message;

import com.john3.api.dto.DispatchMessage;
import com.john3.api.dto.ResultMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** 生产模式：RocketMQ 消息网关 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "taskflow.mq", name = "type", havingValue = "rocketmq")
public class RocketMqGateway implements TaskMessageGateway {

    private final RocketMQTemplate rocketMQTemplate;

    @Value("${taskflow.mq.topic.dispatch:task-dispatch-topic}")
    private String dispatchTopic;

    @Value("${taskflow.mq.topic.result:task-result-topic}")
    private String resultTopic;

    @Override
    public void sendDispatch(DispatchMessage message) {
        rocketMQTemplate.syncSend(dispatchTopic, MessageBuilder.withPayload(message).build());
    }

    @Override
    public void sendResult(ResultMessage message) {
        rocketMQTemplate.syncSend(resultTopic, MessageBuilder.withPayload(message).build());
    }

    @Override
    public void sendRetry(DispatchMessage message, Duration delay) {
        int level = delayLevel(delay);
        rocketMQTemplate.syncSend(dispatchTopic, MessageBuilder.withPayload(message).build(), 3000, level);
    }

    /** RocketMQ 内置延时等级：3=10s, 4=30s, 5=1min, 6=2min */
    static int delayLevel(Duration delay) {
        long seconds = delay.toSeconds();
        if (seconds <= 5) return 2;
        if (seconds <= 10) return 3;
        if (seconds <= 30) return 4;
        if (seconds <= 60) return 5;
        if (seconds <= 120) return 6;
        if (seconds <= 300) return 7;
        return 8;
    }
}
