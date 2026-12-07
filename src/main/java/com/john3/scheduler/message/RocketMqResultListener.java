package com.john3.scheduler.message;

import com.john3.api.dto.ResultMessage;
import com.john3.api.handler.ResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 调度中心消费执行结果 Topic */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "taskflow.mq", name = "type", havingValue = "rocketmq")
@RocketMQMessageListener(
        topic = "${taskflow.mq.topic.result:task-result-topic}",
        consumerGroup = "${taskflow.mq.result-consumer-group:taskflow-scheduler-result}")
public class RocketMqResultListener implements RocketMQListener<ResultMessage> {

    private final ResultHandler resultHandler;

    @Override
    public void onMessage(ResultMessage message) {
        log.debug("收到结果消息: instance={}, status={}", message.getInstanceId(), message.getStatus());
        resultHandler.onResult(message);
    }
}
