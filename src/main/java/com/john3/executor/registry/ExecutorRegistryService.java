package com.john3.executor.registry;

import com.john3.common.entity.ExecutorRegistry;
import com.john3.common.enums.ExecutorStatus;
import com.john3.common.repository.ExecutorRegistryRepository;
import com.john3.executor.config.ExecutorProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/** 执行器注册与心跳，注册表同时供调度中心路由与故障摘除使用 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExecutorRegistryService {

    private final ExecutorRegistryRepository registryRepository;
    private final ExecutorProperties properties;

    @PostConstruct
    public void register() {
        heartbeat();
        log.info("执行器已注册: group={}, address={}", properties.getGroup(), properties.getAddressWithPort());
    }

    @Scheduled(fixedDelayString = "${taskflow.executor.heartbeat-interval-ms:5000}")
    public void heartbeat() {
        String group = properties.getGroup();
        String address = properties.getAddressWithPort();
        ExecutorRegistry registry = registryRepository
                .findByExecutorGroupAndAddress(group, address)
                .orElseGet(ExecutorRegistry::new);
        registry.setExecutorGroup(group);
        registry.setAddress(address);
        registry.setStatus(ExecutorStatus.ONLINE);
        registry.setLastHeartbeat(LocalDateTime.now());
        registryRepository.save(registry);
    }
}
