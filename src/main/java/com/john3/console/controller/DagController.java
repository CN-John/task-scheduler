package com.john3.console.controller;

import com.john3.api.dto.ApiResponse;
import com.john3.api.service.DagService;
import com.john3.common.entity.DagDefinition;
import com.john3.common.repository.DagInstanceRepository;
import com.john3.console.dto.DagSaveRequest;
import com.john3.console.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dags")
@RequiredArgsConstructor
public class DagController {

    private final DagService dagService;
    private final DagInstanceRepository dagInstanceRepository;
    private final CurrentUser currentUser;

    /** 管理员看全部；普通用户只看自己创建的 DAG */
    @GetMapping
    public ApiResponse<?> list() {
        List<DagDefinition> dags = dagService.listDags().stream()
                .filter(dag -> currentUser.canSee(dag.getCreateBy()))
                .toList();
        return ApiResponse.ok(dags);
    }

    @GetMapping("/{dagCode}")
    public ApiResponse<?> get(@PathVariable String dagCode) {
        requireOwnerOfDag(dagCode);
        DagSaveRequest request = new DagSaveRequest();
        request.setDefinition(dagService.getDag(dagCode));
        request.setNodes(dagService.listNodes(dagCode));
        request.setEdges(dagService.listEdges(dagCode));
        return ApiResponse.ok(request);
    }

    /** 新建时写入当前用户为创建人；编辑时校验归属并禁止篡改 createBy */
    @PostMapping
    public ApiResponse<?> save(@RequestBody DagSaveRequest request) {
        DagDefinition definition = request.getDefinition();
        DagDefinition existing = definition.getDagCode() == null ? null
                : dagService.listDags().stream()
                        .filter(d -> definition.getDagCode().equals(d.getDagCode()))
                        .findFirst().orElse(null);
        if (existing == null) {
            definition.setCreateBy(currentUser.requireUsername());
        } else {
            currentUser.requireOwner(existing.getCreateBy());
            definition.setCreateBy(existing.getCreateBy());
        }
        return ApiResponse.ok(dagService.saveDag(
                request.getDefinition(), request.getNodes(), request.getEdges()));
    }

    @PostMapping("/{dagCode}/start")
    public ApiResponse<?> start(@PathVariable String dagCode) {
        requireOwnerOfDag(dagCode);
        return ApiResponse.ok(dagService.startDag(dagCode));
    }

    @GetMapping("/{dagCode}/instances")
    public ApiResponse<?> instances(@PathVariable String dagCode) {
        requireOwnerOfDag(dagCode);
        return ApiResponse.ok(dagService.listDagInstances(dagCode));
    }

    @GetMapping("/instances/{dagInstanceId}/nodes")
    public ApiResponse<?> nodes(@PathVariable Long dagInstanceId) {
        // 通过 DAG 实例反查所属 DAG 的创建人
        String dagCode = dagInstanceRepository.findById(dagInstanceId)
                .map(inst -> inst.getDagCode())
                .orElseThrow(() -> new IllegalArgumentException("DAG 实例不存在: " + dagInstanceId));
        requireOwnerOfDag(dagCode);
        return ApiResponse.ok(dagService.listNodeInstances(dagInstanceId));
    }

    private void requireOwnerOfDag(String dagCode) {
        DagDefinition dag = dagService.listDags().stream()
                .filter(d -> dagCode.equals(d.getDagCode()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("DAG 不存在: " + dagCode));
        currentUser.requireOwner(dag.getCreateBy());
    }
}
