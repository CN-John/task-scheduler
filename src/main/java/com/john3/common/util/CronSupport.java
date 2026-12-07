package com.john3.common.util;

import org.springframework.scheduling.support.CronExpression;

import java.time.LocalDateTime;

/** Cron 表达式解析工具，使用 Spring 的 6/7 位 Cron 实现 */
public final class CronSupport {

    private CronSupport() {
    }

    public static LocalDateTime next(String cron, LocalDateTime from) {
        if (cron == null || cron.isBlank()) {
            throw new IllegalArgumentException("cron 表达式不能为空");
        }
        CronExpression expression = CronExpression.parse(cron);
        LocalDateTime next = expression.next(from);
        if (next == null) {
            throw new IllegalArgumentException("无法计算下一次触发时间: " + cron);
        }
        return next;
    }

    public static boolean valid(String cron) {
        try {
            CronExpression.parse(cron);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
