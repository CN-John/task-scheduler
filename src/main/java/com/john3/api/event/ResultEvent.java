package com.john3.api.event;

import com.john3.api.dto.ResultMessage;
import org.springframework.context.ApplicationEvent;

/** 本地消息总线：执行结果事件 */
public class ResultEvent extends ApplicationEvent {

    private final ResultMessage message;

    public ResultEvent(Object source, ResultMessage message) {
        super(source);
        this.message = message;
    }

    public ResultMessage getMessage() {
        return message;
    }
}
