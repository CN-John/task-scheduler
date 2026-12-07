package com.john3.scheduler.message;

import com.john3.api.dto.ResultMessage;
import com.john3.api.message.ResultReporter;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 本地模式下执行器通过消息网关上报结果 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "taskflow.mq", name = "type", havingValue = "local", matchIfMissing = true)
public class GatewayResultReporter implements ResultReporter {

    private final TaskMessageGateway gateway;

    @Override
    public void report(ResultMessage message) {
        gateway.sendResult(message);
    }
}
