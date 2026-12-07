<template>
  <div>
    <div class="toolbar">
      <el-button type="primary" @click="openDialog()">新建任务</el-button>
      <el-button @click="load">刷新</el-button>
    </div>
    <el-table :data="jobs" size="small" border>
      <el-table-column prop="jobCode" label="编码" width="150" />
      <el-table-column prop="jobName" label="名称" />
      <el-table-column prop="executorHandler" label="Handler" width="170" />
      <el-table-column prop="triggerType" label="触发" width="100" />
      <el-table-column prop="cron" label="Cron" width="150" />
      <el-table-column prop="shardingTotal" label="分片" width="70" />
      <el-table-column prop="routeStrategy" label="路由" width="130" />
      <el-table-column prop="retryCount" label="重试" width="70" />
      <el-table-column prop="createBy" label="创建人" width="100" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button link type="primary" @click="trigger(row)">触发</el-button>
          <el-button link type="warning" @click="toggle(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑任务' : '新建任务'" width="640px">
      <el-form :model="form" label-width="110px" size="small">
        <el-form-item label="任务编码"><el-input v-model="form.jobCode" :disabled="!!form.id" /></el-form-item>
        <el-form-item label="任务名称"><el-input v-model="form.jobName" /></el-form-item>
        <el-form-item label="执行器分组"><el-input v-model="form.executorGroup" /></el-form-item>
        <el-form-item label="Handler">
          <el-select v-model="form.executorHandler" filterable allow-create default-first-option
                     placeholder="选择或直接输入 Bean 名称" style="width:100%" @change="onHandlerChange">
            <el-option v-for="h in handlerOptions" :key="h.value" :label="h.label" :value="h.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="触发方式">
          <el-select v-model="form.triggerType" style="width:100%">
            <el-option v-for="t in ['CRON','FIX_DELAY','ONCE','MQ']" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="Cron" v-if="form.triggerType === 'CRON'"><el-input v-model="form.cron" placeholder="*/10 * * * * *" /></el-form-item>
        <el-form-item label="固定间隔(ms)" v-if="form.triggerType === 'FIX_DELAY'"><el-input-number v-model="form.fixedDelayMs" :min="100" /></el-form-item>
        <el-form-item label="分片数"><el-input-number v-model="form.shardingTotal" :min="1" /></el-form-item>
        <el-form-item label="路由策略">
          <el-select v-model="form.routeStrategy" style="width:100%">
            <el-option v-for="r in ['ROUND','CONSISTENT_HASH','BROADCAST']" :key="r" :label="r" :value="r" />
          </el-select>
        </el-form-item>
        <el-form-item label="超时(ms)"><el-input-number v-model="form.timeoutMs" :min="1000" /></el-form-item>
        <el-form-item label="重试次数"><el-input-number v-model="form.retryCount" :min="0" /></el-form-item>
        <el-form-item label="参数(JSON)"><el-input v-model="form.params" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const jobs = ref([])
const dialogVisible = ref(false)
const handlerOptions = [
  { value: 'httpCallHandler', label: 'httpCallHandler（调用外部 HTTP 接口）' }
]
const blank = () => ({ jobCode: '', jobName: '', executorGroup: 'default', executorHandler: '',
  triggerType: 'CRON', cron: '0 * * * * *', shardingTotal: 1, routeStrategy: 'ROUND',
  timeoutMs: 60000, retryCount: 0, params: '{}', status: 1 })
const form = reactive(blank())

async function load() { jobs.value = await api.jobs() }
function openDialog(row) {
  Object.assign(form, row ? { ...row } : blank())
  dialogVisible.value = true
}
function onHandlerChange(value) {
  const filled = form.params && form.params.trim() !== '{}'
  if (value === 'httpCallHandler' && !filled) {
    form.timeoutMs = 60000
    form.params = JSON.stringify({
      url: 'http://127.0.0.1:8080/api/notify',
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: { jobCode: '${jobCode}', time: '${datetime}' },
      timeoutMs: 10000
    })
  }
}
async function save() {
  await api.saveJob(form)
  ElMessage.success('已保存')
  dialogVisible.value = false
  load()
}
async function trigger(row) {
  ElMessage.success(`已触发，生成 ${await api.triggerJob(row.jobCode)} 个实例`)
  setTimeout(load, 1200)
}
async function toggle(row) {
  await api.enableJob(row.jobCode, row.status !== 1)
  load()
}
async function remove(row) {
  await ElMessageBox.confirm(`确认删除任务 ${row.jobCode}?`, '提示', { type: 'warning' })
  await api.deleteJob(row.jobCode)
  load()
}
onMounted(load)
</script>

<style scoped>
.toolbar { margin-bottom: 14px; }
</style>
