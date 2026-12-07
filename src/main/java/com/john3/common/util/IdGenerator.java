package com.john3.common.util;

import java.util.UUID;

public final class IdGenerator {

    private IdGenerator() {
    }

    public static String traceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
