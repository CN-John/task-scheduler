package com.john3.scheduler.dispatch;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/** 带虚拟节点的一致性哈希，节点变更时只迁移少量 key */
@Component
public class ConsistentHashRouter {

    private static final int VIRTUAL_NODES = 160;

    private final Map<String, TreeMap<Long, String>> rings = new ConcurrentHashMap<>();

    public String route(String group, String key, List<String> nodes) {
        if (nodes == null || nodes.isEmpty()) return null;
        TreeMap<Long, String> ring = rings.computeIfAbsent(group, ignored -> buildRing(nodes));
        // 节点列表变化时重建环
        if (ring.size() != nodes.size() * VIRTUAL_NODES) {
            ring = buildRing(nodes);
            rings.put(group, ring);
        }
        Long hash = hash(key);
        Map.Entry<Long, String> entry = ring.ceilingEntry(hash);
        return entry == null ? ring.firstEntry().getValue() : entry.getValue();
    }

    private TreeMap<Long, String> buildRing(List<String> nodes) {
        TreeMap<Long, String> ring = new TreeMap<>();
        for (String node : nodes) {
            for (int i = 0; i < VIRTUAL_NODES; i++) {
                ring.put(hash(node + "#" + i), node);
            }
        }
        return ring;
    }

    private static Long hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8));
            long result = 0;
            for (int i = 0; i < 8; i++) {
                result = (result << 8) | (digest[i] & 0xff);
            }
            return result;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
