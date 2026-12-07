package com.john3.console.message;

import com.john3.api.event.DispatchEvent;
import com.john3.api.event.ResultEvent;
import com.john3.api.handler.DispatchHandler;
import com.john3.api.handler.ResultHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 本地消息总线桥接：分发事件交给执行器，结果事件交给调度中心 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "taskflow.mq", name = "type", havingValue = "local", matchIfMissing = true)
public class LocalMessageBridge {

    private final DispatchHandler dispatchHandler;
    private final ResultHandler resultHandler;

    @EventListener
    public void onDispatch(DispatchEvent event) {
        dispatchHandler.onDispatch(event.getMessage());
    }

    @EventListener
    public void onResult(ResultEvent event) {
        resultHandler.onResult(event.getMessage());
    }
}
