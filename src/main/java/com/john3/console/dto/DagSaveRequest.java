package com.john3.console.dto;

import com.john3.common.entity.DagDefinition;
import com.john3.common.entity.DagEdge;
import com.john3.common.entity.DagNode;

import java.util.ArrayList;
import java.util.List;

public class DagSaveRequest {

    private DagDefinition definition;
    private List<DagNode> nodes = new ArrayList<>();
    private List<DagEdge> edges = new ArrayList<>();

    public DagDefinition getDefinition() {
        return definition;
    }

    public void setDefinition(DagDefinition definition) {
        this.definition = definition;
    }

    public List<DagNode> getNodes() {
        return nodes;
    }

    public void setNodes(List<DagNode> nodes) {
        this.nodes = nodes;
    }

    public List<DagEdge> getEdges() {
        return edges;
    }

    public void setEdges(List<DagEdge> edges) {
        this.edges = edges;
    }
}
