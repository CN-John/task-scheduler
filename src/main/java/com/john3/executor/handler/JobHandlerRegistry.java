package com.john3.executor.handler;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** 按 Bean 名称注册所有 JobHandler */
@Slf4j
@Component
@RequiredArgsConstructor
public class JobHandlerRegistry {

    private final Map<String, JobHandler> beans;
    private final Map<String, JobHandler> registry = new LinkedHashMap<>();

    @PostConstruct
    public void init() {
        beans.forEach((name, handler) -> {
            registry.put(name, handler);
            registry.put(handler.handlerName(), handler);
            log.info("注册 JobHandler: {} -> {}", name, handler.getClass().getName());
        });
    }

    public JobHandler get(String handler) {
        JobHandler target = registry.get(handler);
        if (target == null) {
            throw new IllegalArgumentException("未找到 JobHandler: " + handler);
        }
        return target;
    }
}
