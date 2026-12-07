package com.john3.common.idempotent;

import java.time.Duration;

/** 幂等判定：同一 key 在 TTL 内只允许成功获取一次 */
public interface IdempotencyStore {

    boolean acquire(String key, Duration ttl);
}
