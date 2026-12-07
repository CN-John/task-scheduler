package com.john3.scheduler.dispatch;

import com.john3.api.dto.DispatchMessage;
import com.john3.common.entity.ExecutorRegistry;
import com.john3.common.entity.JobDefinition;
import com.john3.common.entity.JobInstance;
import com.john3.common.enums.ExecutorStatus;
import com.john3.common.enums.RouteStrategy;
import com.john3.common.repository.ExecutorRegistryRepository;
import com.john3.common.repository.JobInstanceRepository;
import com.john3.common.util.JsonUtil;
import com.john3.scheduler.message.TaskMessageGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** 按路由策略把实例分发到执行器 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DispatchService {

    private final ExecutorRegistryRepository executorRegistryRepository;
    private final JobInstanceRepository instanceRepository;
    private final ConsistentHashRouter consistentHashRouter;
    private final TaskMessageGateway gateway;

    private final Map<String, AtomicInteger> roundCounters = new ConcurrentHashMap<>();

    public List<String> onlineNodes(String group) {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(30);
        return executorRegistryRepository.findByExecutorGroupAndStatus(group, ExecutorStatus.ONLINE)
                .stream()
                .filter(node -> node.getLastHeartbeat() == null || !node.getLastHeartbeat().isBefore(threshold))
                .map(ExecutorRegistry::getAddress)
                .sorted()
                .toList();
    }

    public void dispatch(JobInstance instance, JobDefinition definition) {
        List<String> nodes = onlineNodes(definition.getExecutorGroup());
        if (nodes.isEmpty()) {
            log.warn("执行器分组 {} 无在线节点，实例 {} 保持 WAITING 等待故障转移",
                    definition.getExecutorGroup(), instance.getId());
            return;
        }

        DispatchMessage message = buildMessage(instance, definition);
        switch (definition.getRouteStrategy()) {
            case BROADCAST -> {
                bind(instance, "BROADCAST");
                for (int i = 0; i < nodes.size(); i++) {
                    DispatchMessage copy = copy(message);
                    copy.setBroadcast(true);
                    copy.setExecutorIndex(i);
                    copy.setExecutorCount(nodes.size());
                    gateway.sendDispatch(copy);
                }
            }
            case CONSISTENT_HASH -> {
                String node = consistentHashRouter.route(definition.getExecutorGroup(),
                        definition.getJobCode(), nodes);
                sendTo(instance, message, node);
            }
            case ROUND -> {
                AtomicInteger counter = roundCounters.computeIfAbsent(
                        definition.getExecutorGroup(), key -> new AtomicInteger());
                String node = nodes.get(Math.floorMod(counter.getAndIncrement(), nodes.size()));
                sendTo(instance, message, node);
            }
        }
    }

    /** 失败重试：按 10s / 30s / 1min 递增延时 */
    public void retry(JobInstance instance, JobDefinition definition) {
        List<String> nodes = onlineNodes(definition.getExecutorGroup());
        if (nodes.isEmpty()) return;
        DispatchMessage message = buildMessage(instance, definition);
        message.setRetryTimes(instance.getRetryTimes());
        String node = definition.getRouteStrategy() == RouteStrategy.CONSISTENT_HASH
                ? consistentHashRouter.route(definition.getExecutorGroup(), definition.getJobCode(), nodes)
                : nodes.get(Math.floorMod(instance.getRetryTimes(), nodes.size()));
        message.setBroadcast(false);
        message.setExecutorAddress(node);
        bind(instance, node);
        gateway.sendRetry(message, retryDelay(instance.getRetryTimes()));
    }

    public static Duration retryDelay(int retryTimes) {
        return switch (retryTimes) {
            case 1 -> Duration.ofSeconds(10);
            case 2 -> Duration.ofSeconds(30);
            default -> Duration.ofMinutes(1);
        };
    }

    private void sendTo(JobInstance instance, DispatchMessage message, String node) {
        message.setBroadcast(false);
        message.setExecutorAddress(node);
        bind(instance, node);
        gateway.sendDispatch(message);
    }

    /** 记录实例被分派到哪个节点，供故障转移时定位 */
    private void bind(JobInstance instance, String address) {
        instance.setExecutorAddress(address);
        instanceRepository.save(instance);
    }

    private DispatchMessage buildMessage(JobInstance instance, JobDefinition definition) {
        DispatchMessage message = new DispatchMessage();
        message.setInstanceId(instance.getId());
        message.setJobCode(definition.getJobCode());
        message.setExecutorGroup(definition.getExecutorGroup());
        message.setHandler(definition.getExecutorHandler());
        message.setShardingId(instance.getShardingId());
        message.setShardingTotal(instance.getShardingTotal());
        message.setParams(JsonUtil.toMap(definition.getParams()));
        message.setTraceId(instance.getTraceId());
        message.setTriggerTime(instance.getTriggerTime());
        message.setRetryTimes(instance.getRetryTimes());
        return message;
    }

    private DispatchMessage copy(DispatchMessage source) {
        DispatchMessage target = new DispatchMessage();
        target.setInstanceId(source.getInstanceId());
        target.setJobCode(source.getJobCode());
        target.setExecutorGroup(source.getExecutorGroup());
        target.setExecutorAddress(source.getExecutorAddress());
        target.setHandler(source.getHandler());
        target.setShardingId(source.getShardingId());
        target.setShardingTotal(source.getShardingTotal());
        target.setParams(source.getParams());
        target.setTraceId(source.getTraceId());
        target.setTriggerTime(source.getTriggerTime());
        target.setRetryTimes(source.getRetryTimes());
        return target;
    }
}
