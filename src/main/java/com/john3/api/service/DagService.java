package com.john3.api.service;

import com.john3.common.entity.*;

import java.util.List;

/** DAG 编排服务 */
public interface DagService {

    /** 保存定义，保存前做环检测与引用校验 */
    DagDefinition saveDag(DagDefinition definition, List<DagNode> nodes, List<DagEdge> edges);

    List<DagDefinition> listDags();

    DagDefinition getDag(String dagCode);

    List<DagNode> listNodes(String dagCode);

    List<DagEdge> listEdges(String dagCode);

    /** 启动一次工作流，返回工作流实例 ID */
    Long startDag(String dagCode);

    List<DagInstance> listDagInstances(String dagCode);

    List<DagNodeInstance> listNodeInstances(Long dagInstanceId);
}
