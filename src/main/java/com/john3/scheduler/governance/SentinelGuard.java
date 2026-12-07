package com.john3.scheduler.governance;

import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.Tracer;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRule;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRuleManager;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Sentinel 资源维度：job:submit:{jobCode} 限流、job:exec:{group} 熔断 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "taskflow.sentinel", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SentinelGuard {

    @Value("${taskflow.sentinel.submit-qps:100}")
    private int submitQps;

    private final Set<String> flowResources = ConcurrentHashMap.newKeySet();
    private final Set<String> degradeResources = ConcurrentHashMap.newKeySet();
    private final List<FlowRule> flowRules = new CopyOnWriteArrayList<>();
    private final List<DegradeRule> degradeRules = new CopyOnWriteArrayList<>();

    /** 首次遇到某个任务/分组时动态注册规则，规则保存在进程内存中 */
    public boolean acquire(String jobCode) {
        String resource = "job:submit:" + jobCode;
        if (flowResources.add(resource)) {
            FlowRule rule = new FlowRule();
            rule.setResource(resource);
            rule.setGrade(RuleConstant.FLOW_GRADE_QPS);
            rule.setCount(submitQps);
            flowRules.add(rule);
            FlowRuleManager.loadRules(new ArrayList<>(flowRules));
        }
        try (Entry entry = SphU.entry(resource)) {
            return true;
        } catch (BlockException e) {
            Tracer.trace(e);
            log.warn("任务 {} 提交被 Sentinel 限流，本次触发跳过", jobCode);
            return false;
        }
    }

    public boolean allowExecute(String executorGroup) {
        String resource = "job:exec:" + executorGroup;
        if (degradeResources.add(resource)) {
            DegradeRule rule = new DegradeRule();
            rule.setResource(resource);
            rule.setGrade(RuleConstant.DEGRADE_GRADE_EXCEPTION_COUNT);
            rule.setCount(5);
            rule.setTimeWindow(30);
            rule.setMinRequestAmount(5);
            rule.setStatIntervalMs(60_000);
            degradeRules.add(rule);
            DegradeRuleManager.loadRules(new ArrayList<>(degradeRules));
        }
        try (Entry entry = SphU.entry(resource)) {
            return true;
        } catch (BlockException e) {
            log.warn("执行器分组 {} 被 Sentinel 熔断，跳过本次执行", executorGroup);
            return false;
        }
    }
}
