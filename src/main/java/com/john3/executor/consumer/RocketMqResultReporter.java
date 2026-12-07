package com.john3.executor.consumer;

import com.john3.api.dto.ResultMessage;
import com.john3.api.message.ResultReporter;
import lombok.RequiredArgsConstructor;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/** 生产模式下执行器直接把结果发到结果 Topic */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "taskflow.mq", name = "type", havingValue = "rocketmq")
public class RocketMqResultReporter implements ResultReporter {

    private final RocketMQTemplate rocketMQTemplate;

    @Value("${taskflow.mq.topic.result:task-result-topic}")
    private String resultTopic;

    @Override
    public void report(ResultMessage message) {
        rocketMQTemplate.syncSend(resultTopic, MessageBuilder.withPayload(message).build());
    }
}
