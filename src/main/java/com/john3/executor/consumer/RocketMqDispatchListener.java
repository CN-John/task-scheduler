package com.john3.executor.consumer;

import com.john3.api.dto.DispatchMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.MessageModel;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 生产模式：每个执行器实例使用独立 consumerGroup，保证广播消息都能收到 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "taskflow.mq", name = "type", havingValue = "rocketmq")
@RocketMQMessageListener(
        topic = "${taskflow.mq.topic.dispatch:task-dispatch-topic}",
        consumerGroup = "${taskflow.executor.group}-${server.port:8080}",
        consumeMode = ConsumeMode.CONCURRENTLY,
        messageModel = MessageModel.CLUSTERING)
public class RocketMqDispatchListener implements RocketMQListener<DispatchMessage> {

    private final JobDispatchHandler dispatchHandler;

    @Override
    public void onMessage(DispatchMessage message) {
        log.debug("收到 MQ 分发消息: instance={}, job={}", message.getInstanceId(), message.getJobCode());
        dispatchHandler.onDispatch(message);
    }
}
