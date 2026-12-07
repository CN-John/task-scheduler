package com.john3.api.event;

import com.john3.api.dto.DispatchMessage;
import org.springframework.context.ApplicationEvent;

/** 本地消息总线：任务分发事件 */
public class DispatchEvent extends ApplicationEvent {

    private final DispatchMessage message;

    public DispatchEvent(Object source, DispatchMessage message) {
        super(source);
        this.message = message;
    }

    public DispatchMessage getMessage() {
        return message;
    }
}
