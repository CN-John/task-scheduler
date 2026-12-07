<template>
  <div>
    <div class="toolbar">
      <el-select v-model="selected" placeholder="选择 DAG" style="width:220px" @change="loadDag">
        <el-option v-for="dag in dags" :key="dag.dagCode"
                   :label="dag.dagName + (dag.createBy ? '（' + dag.createBy + '）' : '')" :value="dag.dagCode" />
      </el-select>
      <el-button type="primary" @click="createNew">新建 DAG</el-button>
      <el-button type="success" :disabled="!definition?.dagCode" @click="save">保存</el-button>
      <el-button :disabled="!definition?.dagCode" @click="start">运行一次</el-button>
      <el-button @click="load">刷新列表</el-button>
    </div>

    <template v-if="definition">
      <el-card shadow="never">
        <el-form :model="definition" inline size="small">
          <el-form-item label="编码"><el-input v-model="definition.dagCode" style="width:180px" /></el-form-item>
          <el-form-item label="名称"><el-input v-model="definition.dagName" style="width:180px" /></el-form-item>
          <el-form-item label="描述"><el-input v-model="definition.description" style="width:320px" /></el-form-item>
        </el-form>
      </el-card>

      <el-row :gutter="16" style="margin-top:16px">
        <el-col :span="18">
          <el-card shadow="never" header="DAG 设计器（拖动节点调整位置）">
            <div ref="canvas" class="canvas">
              <svg class="lines">
                <line v-for="(line, i) in lines" :key="i" :x1="line.x1" :y1="line.y1"
                      :x2="line.x2" :y2="line.y2" marker-end="url(#arrow)" />
                <defs>
                  <marker id="arrow" markerWidth="8" markerHeight="8" refX="7" refY="3" orient="auto">
                    <path d="M0,0 L0,6 L8,3 z" fill="#909399" />
                  </marker>
                </defs>
              </svg>
              <div v-for="node in nodes" :key="node.nodeCode" class="node"
                   :style="{ left: (node.posX || 0) + 'px', top: (node.posY || 0) + 'px' }"
                   @mousedown="startDrag($event, node)">
                <div class="node-title">{{ node.nodeCode }}</div>
                <div class="node-sub">{{ node.nodeType }} · {{ node.jobCode || '-' }}</div>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="never" header="添加节点">
            <el-form :model="newNode" size="small" label-width="70px">
              <el-form-item label="编码"><el-input v-model="newNode.nodeCode" /></el-form-item>
              <el-form-item label="任务"><el-select v-model="newNode.jobCode" clearable>
                <el-option v-for="job in jobs" :key="job.jobCode" :label="job.jobCode" :value="job.jobCode" />
              </el-select></el-form-item>
              <el-form-item label="类型"><el-select v-model="newNode.nodeType">
                <el-option v-for="t in ['START','TASK','END']" :key="t" :label="t" :value="t" />
              </el-select></el-form-item>
              <el-form-item label="失败策略"><el-select v-model="newNode.failStrategy">
                <el-option v-for="s in ['TERMINATE','SKIP','COMPENSATE']" :key="s" :label="s" :value="s" />
              </el-select></el-form-item>
              <el-button type="primary" size="small" @click="addNode">添加</el-button>
            </el-form>
          </el-card>
          <el-card shadow="never" header="添加连线" style="margin-top:16px">
            <el-select v-model="edgeFrom" placeholder="起点" size="small" style="width:100%">
              <el-option v-for="node in nodes" :key="node.nodeCode" :label="node.nodeCode" :value="node.nodeCode" />
            </el-select>
            <el-select v-model="edgeTo" placeholder="终点" size="small" style="width:100%;margin-top:8px">
              <el-option v-for="node in nodes" :key="node.nodeCode" :label="node.nodeCode" :value="node.nodeCode" />
            </el-select>
            <el-button size="small" style="margin-top:8px" @click="addEdge">连线</el-button>
            <div class="edge-list">
              <div v-for="(edge, i) in edges" :key="i">
                {{ edge.fromNode }} → {{ edge.toNode }}
                <el-button link type="danger" @click="edges.splice(i, 1)">删除</el-button>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>

      <el-card shadow="never" style="margin-top:16px" header="最近运行">
        <el-table :data="dagInstances" size="small">
          <el-table-column prop="id" label="实例" width="80" />
          <el-table-column prop="status" label="状态" width="110" />
          <el-table-column prop="startTime" label="开始" />
          <el-table-column prop="endTime" label="结束" />
          <el-table-column label="节点状态">
            <template #default="{ row }">
              <el-button link type="primary" @click="showNodes(row)">查看</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </template>
    <el-empty v-else description="请选择或新建 DAG" />

    <el-dialog v-model="nodeDialog" title="节点运行状态" width="600px">
      <el-table :data="nodeStates" size="small">
        <el-table-column prop="nodeCode" label="节点" />
        <el-table-column prop="status" label="状态" />
        <el-table-column prop="message" label="说明" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const dags = ref([])
const jobs = ref([])
const selected = ref('')
const definition = ref(null)
const nodes = ref([])
const edges = ref([])
const dagInstances = ref([])
const nodeStates = ref([])
const nodeDialog = ref(false)
const canvas = ref(null)
const edgeFrom = ref('')
const edgeTo = ref('')
const newNode = reactive({ nodeCode: '', jobCode: '', nodeType: 'TASK', failStrategy: 'TERMINATE' })

const lines = computed(() => edges.value.map(edge => {
  const from = nodes.value.find(n => n.nodeCode === edge.fromNode)
  const to = nodes.value.find(n => n.nodeCode === edge.toNode)
  if (!from || !to) return null
  return { x1: (from.posX || 0) + 120, y1: (from.posY || 0) + 25,
           x2: (to.posX || 0), y2: (to.posY || 0) + 25 }
}).filter(Boolean))

async function load() {
  dags.value = await api.dags()
  jobs.value = await api.jobs()
}
async function loadDag() {
  if (!selected.value) return
  const data = await api.dag(selected.value)
  definition.value = data.definition
  nodes.value = data.nodes
  edges.value = data.edges
  dagInstances.value = await api.dagInstances(selected.value)
}
function createNew() {
  definition.value = { dagCode: '', dagName: '', description: '', status: 1 }
  nodes.value = []
  edges.value = []
  dagInstances.value = []
}
async function save() {
  definition.value = await api.saveDag({ definition: definition.value, nodes: nodes.value, edges: edges.value })
  ElMessage.success('DAG 已保存，环检测通过')
  selected.value = definition.value.dagCode
  load()
}
async function start() {
  const id = await api.startDag(definition.value.dagCode)
  ElMessage.success(`工作流实例 ${id} 已启动`)
  dagInstances.value = await api.dagInstances(definition.value.dagCode)
}
function addNode() {
  if (!newNode.nodeCode) return
  nodes.value.push({ ...newNode, posX: 100 + nodes.value.length * 140, posY: 80 })
  newNode.nodeCode = ''
}
function addEdge() {
  if (!edgeFrom.value || !edgeTo.value) return
  edges.value.push({ fromNode: edgeFrom.value, toNode: edgeTo.value })
}
async function showNodes(row) {
  nodeStates.value = await api.nodeInstances(row.id)
  nodeDialog.value = true
}
function startDrag(event, node) {
  const rect = canvas.value.getBoundingClientRect()
  const offsetX = event.clientX - rect.left - (node.posX || 0)
  const offsetY = event.clientY - rect.top - (node.posY || 0)
  const move = e => {
    node.posX = Math.max(0, e.clientX - rect.left - offsetX)
    node.posY = Math.max(0, e.clientY - rect.top - offsetY)
  }
  const up = () => {
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', up)
  }
  window.addEventListener('mousemove', move)
  window.addEventListener('mouseup', up)
}
onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; }
.canvas { position: relative; height: 420px; background: #fafbfc; border: 1px dashed #dcdfe6; overflow: hidden; }
.lines { position: absolute; left: 0; top: 0; width: 100%; height: 100%; }
.lines line { stroke: #909399; stroke-width: 2; }
.node { position: absolute; width: 120px; min-height: 50px; background: #fff; border: 1px solid #409eff;
        border-radius: 6px; padding: 6px 8px; cursor: move; box-shadow: 0 2px 6px rgba(0,0,0,.08); user-select: none; }
.node-title { font-weight: 600; font-size: 13px; }
.node-sub { font-size: 11px; color: #6b7280; margin-top: 4px; }
.edge-list { margin-top: 12px; font-size: 12px; color: #4b5563; }
</style>
