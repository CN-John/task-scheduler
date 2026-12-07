package com.john3.coordinator.flow;

import com.john3.api.service.DagNodeTrigger;
import com.john3.api.service.DagService;
import com.john3.common.entity.*;
import com.john3.common.enums.DagNodeType;
import com.john3.common.enums.DagStatus;
import com.john3.common.enums.FailStrategy;
import com.john3.common.enums.InstanceStatus;
import com.john3.common.repository.*;
import com.john3.common.util.IdGenerator;
import com.john3.coordinator.graph.ConditionEvaluator;
import com.john3.coordinator.graph.DagGraph;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** DAG 定义管理与流程流转 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DagFlowService implements DagService {

    private final DagDefinitionRepository dagDefinitionRepository;
    private final DagNodeRepository dagNodeRepository;
    private final DagEdgeRepository dagEdgeRepository;
    private final DagInstanceRepository dagInstanceRepository;
    private final DagNodeInstanceRepository dagNodeInstanceRepository;
    private final DagNodeTrigger dagNodeTrigger;
    private final ConditionEvaluator conditionEvaluator;

    @Override
    @Transactional
    public DagDefinition saveDag(DagDefinition definition, List<DagNode> nodes, List<DagEdge> edges) {
        if (definition.getDagCode() == null || definition.getDagCode().isBlank()) {
            throw new IllegalArgumentException("dagCode 不能为空");
        }
        DagGraph graph = DagGraph.of(nodes, edges);
        graph.validate();

        dagDefinitionRepository.findByDagCode(definition.getDagCode())
                .filter(existing -> !Objects.equals(existing.getId(), definition.getId()))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("DAG 编码已存在: " + definition.getDagCode());
                });

        nodes.forEach(node -> node.setDagCode(definition.getDagCode()));
        edges.forEach(edge -> edge.setDagCode(definition.getDagCode()));
        dagDefinitionRepository.save(definition);
        dagNodeRepository.deleteByDagCode(definition.getDagCode());
        dagEdgeRepository.deleteByDagCode(definition.getDagCode());
        dagNodeRepository.saveAll(nodes);
        dagEdgeRepository.saveAll(edges);
        log.info("DAG {} 已保存，节点 {} 个，边 {} 条", definition.getDagCode(), nodes.size(), edges.size());
        return definition;
    }

    @Override
    public List<DagDefinition> listDags() {
        return dagDefinitionRepository.findAll();
    }

    @Override
    public DagDefinition getDag(String dagCode) {
        return dagDefinitionRepository.findByDagCode(dagCode)
                .orElseThrow(() -> new IllegalArgumentException("DAG 不存在: " + dagCode));
    }

    @Override
    public List<DagNode> listNodes(String dagCode) {
        return dagNodeRepository.findByDagCode(dagCode);
    }

    @Override
    public List<DagEdge> listEdges(String dagCode) {
        return dagEdgeRepository.findByDagCode(dagCode);
    }

    @Override
    @Transactional
    public Long startDag(String dagCode) {
        DagDefinition definition = getDag(dagCode);
        if (!Integer.valueOf(1).equals(definition.getStatus())) {
            throw new IllegalStateException("DAG 已禁用: " + dagCode);
        }
        List<DagNode> nodes = listNodes(dagCode);
        List<DagEdge> edges = listEdges(dagCode);
        DagGraph graph = DagGraph.of(nodes, edges);
        graph.validate();

        DagInstance instance = new DagInstance();
        instance.setDagCode(dagCode);
        instance.setTraceId(IdGenerator.traceId());
        instance = dagInstanceRepository.save(instance);

        List<DagNodeInstance> nodeInstances = new ArrayList<>();
        for (DagNode node : nodes) {
            DagNodeInstance nodeInstance = new DagNodeInstance();
            nodeInstance.setDagInstanceId(instance.getId());
            nodeInstance.setDagCode(dagCode);
            nodeInstance.setNodeCode(node.getNodeCode());
            nodeInstances.add(nodeInstance);
        }
        dagNodeInstanceRepository.saveAll(nodeInstances);

        DagNode start = nodes.stream()
                .filter(node -> node.getNodeType() == DagNodeType.START)
                .findFirst().orElseThrow();
        completeNode(instance.getId(), start.getNodeCode(), InstanceStatus.SUCCESS, "START");
        advance(instance.getId(), graph, start.getNodeCode(), InstanceStatus.SUCCESS);
        log.info("DAG {} 工作流实例 {} 已启动", dagCode, instance.getId());
        return instance.getId();
    }

    @Override
    public List<DagInstance> listDagInstances(String dagCode) {
        return dagInstanceRepository.findByDagCode(dagCode);
    }

    @Override
    public List<DagNodeInstance> listNodeInstances(Long dagInstanceId) {
        return dagNodeInstanceRepository.findByDagInstanceId(dagInstanceId);
    }

    /** 调度中心在任务实例到达终态时回调 */
    @Transactional
    public void onNodeResult(JobInstance jobInstance) {
        if (jobInstance.getDagInstanceId() == null || jobInstance.getNodeCode() == null) return;
        DagNodeInstance nodeInstance = dagNodeInstanceRepository
                .findByDagInstanceIdAndNodeCode(jobInstance.getDagInstanceId(), jobInstance.getNodeCode())
                .orElse(null);
        if (nodeInstance == null || nodeInstance.getStatus().isTerminal()) return;

        InstanceStatus status = jobInstance.getStatus() == InstanceStatus.SUCCESS
                ? InstanceStatus.SUCCESS : InstanceStatus.FAILED;
        completeNode(jobInstance.getDagInstanceId(), jobInstance.getNodeCode(), status,
                jobInstance.getErrorMessage());

        DagInstance dagInstance = dagInstanceRepository.findById(jobInstance.getDagInstanceId()).orElse(null);
        if (dagInstance == null) return;
        DagGraph graph = DagGraph.of(listNodes(dagInstance.getDagCode()), listEdges(dagInstance.getDagCode()));
        if (status == InstanceStatus.SUCCESS) {
            advance(dagInstance.getId(), graph, jobInstance.getNodeCode(), status);
        } else {
            handleFailure(dagInstance, graph, jobInstance.getNodeCode());
        }
    }

    private void advance(Long dagInstanceId, DagGraph graph, String fromNode, InstanceStatus fromStatus) {
        for (DagEdge edge : graph.outgoing(fromNode)) {
            Map<String, Object> vars = new HashMap<>();
            vars.put("status", fromStatus.name());
            vars.put("fromNode", fromNode);
            vars.put("toNode", edge.getToNode());
            if (!conditionEvaluator.evaluate(edge.getConditionExpr(), vars)) {
                log.info("DAG 实例 {} 边 {}->{} 条件不满足，跳过", dagInstanceId, fromNode, edge.getToNode());
                continue;
            }
            if (predecessorsSatisfied(dagInstanceId, graph, edge.getToNode())) {
                triggerNode(dagInstanceId, graph, edge.getToNode());
            }
        }
        checkComplete(dagInstanceId, graph);
    }

    private boolean predecessorsSatisfied(Long dagInstanceId, DagGraph graph, String nodeCode) {
        return graph.incoming(nodeCode).stream().allMatch(edge -> {
            Map<String, Object> vars = Map.of(
                    "status", statusOf(dagInstanceId, edge.getFromNode()).name(),
                    "fromNode", edge.getFromNode(),
                    "toNode", nodeCode);
            return statusOf(dagInstanceId, edge.getFromNode()) == InstanceStatus.SUCCESS
                    && conditionEvaluator.evaluate(edge.getConditionExpr(), vars);
        });
    }

    private void triggerNode(Long dagInstanceId, DagGraph graph, String nodeCode) {
        DagNode node = graph.node(nodeCode);
        DagNodeInstance nodeInstance = dagNodeInstanceRepository
                .findByDagInstanceIdAndNodeCode(dagInstanceId, nodeCode).orElse(null);
        if (nodeInstance == null || nodeInstance.getStatus() != InstanceStatus.WAITING) return;

        if (node.getNodeType() == DagNodeType.END) {
            completeNode(dagInstanceId, nodeCode, InstanceStatus.SUCCESS, "END");
            checkComplete(dagInstanceId, graph);
            return;
        }
        if (node.getNodeType() == DagNodeType.START || node.getJobCode() == null) {
            completeNode(dagInstanceId, nodeCode, InstanceStatus.SUCCESS, "auto");
            advance(dagInstanceId, graph, nodeCode, InstanceStatus.SUCCESS);
            return;
        }

        int count = dagNodeTrigger.trigger(node.getJobCode(), dagInstanceId, nodeCode, LocalDateTime.now());
        if (count > 0) {
            completeNode(dagInstanceId, nodeCode, InstanceStatus.RUNNING, null);
        } else {
            log.warn("DAG 节点 {} 触发任务 {} 未生成实例，保持 WAITING", nodeCode, node.getJobCode());
        }
    }

    private void handleFailure(DagInstance dagInstance, DagGraph graph, String failedNode) {
        DagNode node = graph.node(failedNode);
        FailStrategy strategy = node == null ? FailStrategy.TERMINATE : node.getFailStrategy();
        Set<String> descendants = descendants(graph, failedNode);

        if (strategy == FailStrategy.TERMINATE) {
            dagInstance.setStatus(DagStatus.FAILED);
            dagInstance.setEndTime(LocalDateTime.now());
            dagInstanceRepository.save(dagInstance);
            markWaitingAs(dagInstance.getId(), graph.nodes().stream().map(DagNode::getNodeCode).toList(),
                    InstanceStatus.SKIPPED, "上游节点失败");
            return;
        }
        if (strategy == FailStrategy.SKIP) {
            markWaitingAs(dagInstance.getId(), new ArrayList<>(descendants),
                    InstanceStatus.SKIPPED, "前置失败，跳过");
            checkComplete(dagInstance.getId(), graph);
            return;
        }
        // COMPENSATE：尝试触发补偿任务，失败节点仍标记失败，下游跳过
        if (node != null && node.getJobCode() != null) {
            String compensateJob = node.getJobCode() + "_compensate";
            try {
                int count = dagNodeTrigger.trigger(compensateJob, dagInstance.getId(),
                        nodeCodeOf(graph, compensateJob), LocalDateTime.now());
                log.info("DAG {} 补偿任务 {} 触发结果: {} 个实例", dagInstance.getDagCode(), compensateJob, count);
            } catch (Exception e) {
                log.warn("补偿任务 {} 不存在或触发失败", compensateJob, e);
            }
        }
        markWaitingAs(dagInstance.getId(), new ArrayList<>(descendants),
                InstanceStatus.SKIPPED, "前置失败，执行补偿后跳过");
        checkComplete(dagInstance.getId(), graph);
    }

    private String nodeCodeOf(DagGraph graph, String jobCode) {
        return graph.nodes().stream()
                .filter(node -> jobCode.equals(node.getJobCode()))
                .map(DagNode::getNodeCode)
                .findFirst().orElse("compensate");
    }

    private Set<String> descendants(DagGraph graph, String from) {
        Set<String> result = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(from);
        while (!queue.isEmpty()) {
            String current = queue.poll();
            for (DagEdge edge : graph.outgoing(current)) {
                if (result.add(edge.getToNode())) queue.add(edge.getToNode());
            }
        }
        return result;
    }

    private void markWaitingAs(Long dagInstanceId, Collection<String> nodeCodes,
                               InstanceStatus status, String message) {
        for (String nodeCode : nodeCodes) {
            dagNodeInstanceRepository.findByDagInstanceIdAndNodeCode(dagInstanceId, nodeCode)
                    .filter(node -> node.getStatus() == InstanceStatus.WAITING)
                    .ifPresent(node -> {
                        node.setStatus(status);
                        node.setMessage(message);
                        node.setEndTime(LocalDateTime.now());
                        dagNodeInstanceRepository.save(node);
                    });
        }
    }

    private void checkComplete(Long dagInstanceId, DagGraph graph) {
        List<DagNodeInstance> states = dagNodeInstanceRepository.findByDagInstanceId(dagInstanceId);
        boolean pending = states.stream().anyMatch(state -> !state.getStatus().isTerminal());
        if (pending) return;

        DagInstance dagInstance = dagInstanceRepository.findById(dagInstanceId).orElse(null);
        if (dagInstance == null || dagInstance.getStatus() != DagStatus.RUNNING) return;

        boolean failed = states.stream().anyMatch(state ->
                state.getStatus() == InstanceStatus.FAILED || state.getStatus() == InstanceStatus.TIMEOUT);
        dagInstance.setStatus(failed ? DagStatus.FAILED : DagStatus.SUCCESS);
        dagInstance.setEndTime(LocalDateTime.now());
        dagInstanceRepository.save(dagInstance);
        log.info("DAG 实例 {} 完成，状态 {}", dagInstanceId, dagInstance.getStatus());
    }

    private InstanceStatus statusOf(Long dagInstanceId, String nodeCode) {
        return dagNodeInstanceRepository.findByDagInstanceIdAndNodeCode(dagInstanceId, nodeCode)
                .map(DagNodeInstance::getStatus)
                .orElse(InstanceStatus.WAITING);
    }

    private void completeNode(Long dagInstanceId, String nodeCode, InstanceStatus status, String message) {
        dagNodeInstanceRepository.findByDagInstanceIdAndNodeCode(dagInstanceId, nodeCode)
                .ifPresent(node -> {
                    node.setStatus(status);
                    node.setMessage(message);
                    if (status == InstanceStatus.RUNNING) {
                        node.setStartTime(LocalDateTime.now());
                    } else if (status.isTerminal()) {
                        if (node.getStartTime() == null) node.setStartTime(LocalDateTime.now());
                        node.setEndTime(LocalDateTime.now());
                    }
                    dagNodeInstanceRepository.save(node);
                });
    }
}
