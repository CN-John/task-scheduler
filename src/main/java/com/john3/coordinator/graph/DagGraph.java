package com.john3.coordinator.graph;

import com.john3.common.entity.DagEdge;
import com.john3.common.entity.DagNode;
import com.john3.common.enums.DagNodeType;

import java.util.*;

/** DAG 图模型：环检测（DFS 三色标记）与拓扑排序（Kahn） */
public class DagGraph {

    private final Map<String, DagNode> nodes = new LinkedHashMap<>();
    private final List<DagEdge> edges = new ArrayList<>();

    private DagGraph() {
    }

    public static DagGraph of(List<DagNode> nodes, List<DagEdge> edges) {
        DagGraph graph = new DagGraph();
        nodes.forEach(node -> graph.nodes.put(node.getNodeCode(), node));
        graph.edges.addAll(edges);
        return graph;
    }

    public Collection<DagNode> nodes() {
        return nodes.values();
    }

    public DagNode node(String code) {
        return nodes.get(code);
    }

    public List<DagEdge> outgoing(String nodeCode) {
        return edges.stream().filter(edge -> edge.getFromNode().equals(nodeCode)).toList();
    }

    public List<DagEdge> incoming(String nodeCode) {
        return edges.stream().filter(edge -> edge.getToNode().equals(nodeCode)).toList();
    }

    /** 校验节点引用、START/END 存在性、无环 */
    public void validate() {
        if (nodes.isEmpty()) throw new IllegalArgumentException("DAG 至少需要一个节点");
        long start = nodes.values().stream()
                .filter(node -> node.getNodeType() == DagNodeType.START).count();
        long end = nodes.values().stream()
                .filter(node -> node.getNodeType() == DagNodeType.END).count();
        if (start != 1) throw new IllegalArgumentException("DAG 必须有且只有一个 START 节点");
        if (end < 1) throw new IllegalArgumentException("DAG 至少需要一个 END 节点");
        for (DagEdge edge : edges) {
            if (!nodes.containsKey(edge.getFromNode()) || !nodes.containsKey(edge.getToNode())) {
                throw new IllegalArgumentException("边引用了不存在的节点: "
                        + edge.getFromNode() + " -> " + edge.getToNode());
            }
            if (nodes.get(edge.getFromNode()).getNodeType() == DagNodeType.END) {
                throw new IllegalArgumentException("END 节点不能有出边: " + edge.getFromNode());
            }
            if (nodes.get(edge.getToNode()).getNodeType() == DagNodeType.START) {
                throw new IllegalArgumentException("START 节点不能有入边: " + edge.getToNode());
            }
            if (nodes.get(edge.getToNode()).getNodeType() == DagNodeType.TASK
                    && nodes.get(edge.getToNode()).getJobCode() == null) {
                throw new IllegalArgumentException("TASK 节点必须关联 jobCode: " + edge.getToNode());
            }
        }
        if (hasCycle()) throw new IllegalArgumentException("DAG 中存在环");
    }

    /** DFS 三色标记：白=未访问，灰=访问中，黑=已完成 */
    public boolean hasCycle() {
        Map<String, Integer> colors = new HashMap<>();
        for (String node : nodes.keySet()) {
            if (visit(node, colors)) return true;
        }
        return false;
    }

    private boolean visit(String node, Map<String, Integer> colors) {
        if (colors.getOrDefault(node, 0) == 1) return true;
        if (colors.getOrDefault(node, 0) == 2) return false;
        colors.put(node, 1);
        for (DagEdge edge : outgoing(node)) {
            if (visit(edge.getToNode(), colors)) return true;
        }
        colors.put(node, 2);
        return false;
    }

    /** Kahn 算法拓扑排序 */
    public List<String> topologicalSort() {
        Map<String, Integer> indegree = new LinkedHashMap<>();
        nodes.keySet().forEach(node -> indegree.put(node, 0));
        Map<String, List<String>> adjacency = new LinkedHashMap<>();
        nodes.keySet().forEach(node -> adjacency.put(node, new ArrayList<>()));
        for (DagEdge edge : edges) {
            if (indegree.containsKey(edge.getFromNode()) && indegree.containsKey(edge.getToNode())) {
                adjacency.get(edge.getFromNode()).add(edge.getToNode());
                indegree.merge(edge.getToNode(), 1, Integer::sum);
            }
        }
        Deque<String> queue = new ArrayDeque<>();
        indegree.entrySet().stream()
                .filter(entry -> entry.getValue() == 0)
                .map(Map.Entry::getKey)
                .forEach(queue::add);
        List<String> result = new ArrayList<>();
        while (!queue.isEmpty()) {
            String current = queue.poll();
            result.add(current);
            for (String next : adjacency.get(current)) {
                int left = indegree.merge(next, -1, Integer::sum);
                if (left == 0) queue.add(next);
            }
        }
        if (result.size() != nodes.size()) throw new IllegalArgumentException("DAG 中存在环");
        return result;
    }
}
