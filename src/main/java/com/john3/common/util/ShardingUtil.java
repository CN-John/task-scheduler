package com.john3.common.util;

/** 分片路由工具：业务方按 id % total == shardingId 过滤自己负责的数据 */
public final class ShardingUtil {

    private ShardingUtil() {
    }

    public static boolean owns(long businessId, int shardingId, int shardingTotal) {
        if (shardingTotal <= 0) {
            throw new IllegalArgumentException("shardingTotal 必须大于 0");
        }
        return Math.floorMod(businessId, shardingTotal) == shardingId;
    }

    /** 广播时第 instanceIndex 个执行器认领 shardingId % instanceCount == instanceIndex 的分片 */
    public static boolean owns(int instanceIndex, int instanceCount, int shardingId, int shardingTotal) {
        if (instanceCount <= 0 || shardingTotal <= 0) return false;
        return Math.floorMod(shardingId, instanceCount) == instanceIndex;
    }
}
