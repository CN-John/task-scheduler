package com.john3.scheduler.core;

import com.john3.api.service.DagNodeTrigger;
import com.john3.common.entity.JobDefinition;
import com.john3.common.repository.JobDefinitionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class DagNodeTriggerImpl implements DagNodeTrigger {

    private final JobDefinitionRepository definitionRepository;
    private final InstanceService instanceService;

    @Override
    public int trigger(String jobCode, Long dagInstanceId, String nodeCode, LocalDateTime triggerTime) {
        JobDefinition definition = definitionRepository.findByJobCode(jobCode)
                .orElseThrow(() -> new IllegalArgumentException("DAG 节点引用的任务不存在: " + jobCode));
        return instanceService.fire(definition, triggerTime, dagInstanceId, nodeCode);
    }
}
