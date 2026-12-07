package com.john3.scheduler.trigger;

import com.john3.common.entity.JobDefinition;
import com.john3.common.repository.JobDefinitionRepository;
import com.john3.scheduler.core.InstanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** 每秒扫描到期任务；近 1 分钟的触发交给时间轮精确执行 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TriggerScanner {

    private final JobDefinitionRepository definitionRepository;
    private final InstanceService instanceService;
    private final JobTimeWheel timeWheel;

    @Value("${taskflow.scan.batch-size:100}")
    private int batchSize;

    @Scheduled(fixedDelayString = "${taskflow.scan.interval-ms:1000}")
    public void scan() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime horizon = now.plusSeconds(1);
        var jobs = definitionRepository.findByStatusAndNextTriggerTimeLessThanEqual(
                1, horizon, PageRequest.of(0, batchSize));
        for (JobDefinition definition : jobs) {
            LocalDateTime triggerTime = definition.getNextTriggerTime();
            if (triggerTime == null) continue;
            if (triggerTime.isBefore(now.minusSeconds(5))) {
                log.warn("任务 {} 错过触发时间 {}，跳过补跑并从当前时间重新排期",
                        definition.getJobCode(), triggerTime);
                instanceService.skipMissed(definition, now);
                continue;
            }
            try {
                if (triggerTime.isAfter(now)) {
                    timeWheel.schedule(triggerTime, () -> instanceService.fire(definition, triggerTime, null, null));
                } else {
                    instanceService.fire(definition, triggerTime, null, null);
                }
            } catch (Exception e) {
                log.error("扫描触发任务 {} 失败", definition.getJobCode(), e);
            }
        }
    }
}
