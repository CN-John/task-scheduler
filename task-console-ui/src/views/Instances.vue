<template>
  <div>
    <div class="toolbar">
      <el-select v-model="filters.jobCode" clearable placeholder="全部任务" style="width:200px" @change="load">
        <el-option v-for="job in jobs" :key="job.jobCode" :label="job.jobCode" :value="job.jobCode" />
      </el-select>
      <el-select v-model="filters.status" clearable placeholder="全部状态" style="width:160px" @change="load">
        <el-option v-for="s in ['WAITING','RUNNING','SUCCESS','FAILED','TIMEOUT','SKIPPED']" :key="s" :label="s" :value="s" />
      </el-select>
      <el-button @click="load">刷新</el-button>
    </div>
    <el-table :data="instances" size="small" border>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="jobCode" label="任务" width="160" />
      <el-table-column prop="triggerTime" label="触发时间" width="170" />
      <el-table-column label="分片" width="90">
        <template #default="{ row }">{{ row.shardingId }}/{{ row.shardingTotal }}</template>
      </el-table-column>
      <el-table-column prop="executorAddress" label="执行器" width="140" />
      <el-table-column prop="status" label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="tagType(row.status)" size="small">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="retryTimes" label="重试" width="70" />
      <el-table-column prop="traceId" label="TraceId" min-width="180" />
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="showLogs(row)">日志</el-button>
          <el-button link type="warning" @click="retry(row)">重试</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-drawer v-model="drawer" :title="`实例 ${current?.id} 日志`" size="45%">
      <el-timeline>
        <el-timeline-item v-for="log in logs" :key="log.id" :timestamp="log.logTime">
          {{ log.logContent }}
        </el-timeline-item>
      </el-timeline>
      <el-empty v-if="!logs.length" description="暂无日志" />
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const jobs = ref([])
const instances = ref([])
const filters = reactive({ jobCode: '', status: '' })
const drawer = ref(false)
const current = ref(null)
const logs = ref([])

async function load() {
  jobs.value = await api.jobs()
  instances.value = await api.instances({
    jobCode: filters.jobCode || undefined,
    status: filters.status || undefined,
    limit: 200
  })
}
function tagType(status) {
  return { SUCCESS: 'success', FAILED: 'danger', TIMEOUT: 'warning', RUNNING: 'primary' }[status] || 'info'
}
async function showLogs(row) {
  current.value = row
  logs.value = await api.logs(row.id)
  drawer.value = true
}
async function retry(row) {
  await api.retryInstance(row.id)
  ElMessage.success('已提交重试')
  load()
}
onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; }
</style>
