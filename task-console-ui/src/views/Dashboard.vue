<template>
  <div>
    <el-row :gutter="16">
      <el-col :span="6" v-for="card in cards" :key="card.label">
        <el-card shadow="never">
          <div class="card-label">{{ card.label }}</div>
          <div class="card-value">{{ card.value }}</div>
        </el-card>
      </el-col>
    </el-row>
    <el-card shadow="never" style="margin-top:16px" header="实例状态分布">
      <el-row :gutter="12">
        <el-col :span="4" v-for="(count, status) in overview.instanceStatus || {}" :key="status">
          <div class="status-item">
            <span>{{ status }}</span>
            <strong>{{ count }}</strong>
          </div>
        </el-col>
      </el-row>
    </el-card>
    <el-card shadow="never" style="margin-top:16px" header="执行器列表">
      <el-table :data="executors" size="small">
        <el-table-column prop="executorGroup" label="分组" />
        <el-table-column prop="address" label="地址" />
        <el-table-column prop="status" label="状态">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ONLINE' ? 'success' : 'danger'" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="lastHeartbeat" label="最后心跳" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'

const overview = ref({})
const executors = ref([])
const cards = computed(() => [
  { label: '任务总数', value: overview.value.jobCount || 0 },
  { label: '启用任务', value: overview.value.enabledJobCount || 0 },
  { label: '执行器', value: overview.value.executorCount || 0 },
  { label: '运行中实例', value: overview.value.instanceStatus?.RUNNING || 0 }
])

onMounted(async () => {
  overview.value = await api.overview()
  executors.value = await api.executors()
})
</script>

<style scoped>
.card-label { color: #6b7280; font-size: 13px; }
.card-value { font-size: 28px; font-weight: 600; margin-top: 8px; }
.status-item { display: flex; justify-content: space-between; padding: 10px 14px; background: #f7f8fa; border-radius: 6px; }
</style>
