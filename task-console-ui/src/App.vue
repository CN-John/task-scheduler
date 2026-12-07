<template>
  <div v-if="$route.path === '/login'">
    <router-view />
  </div>
  <el-container v-else style="height: 100vh">
    <el-aside width="210px" class="aside">
      <div class="logo">TaskFlow 调度台</div>
      <el-menu router :default-active="$route.path" background-color="#1f2430" text-color="#c9d1d9" active-text-color="#409eff">
        <el-menu-item index="/dashboard"><el-icon><DataBoard /></el-icon>运行看板</el-menu-item>
        <el-menu-item index="/jobs"><el-icon><Tickets /></el-icon>任务定义</el-menu-item>
        <el-menu-item index="/instances"><el-icon><List /></el-icon>执行实例</el-menu-item>
        <el-menu-item index="/dags"><el-icon><Share /></el-icon>DAG 编排</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span>{{ $route.meta.title }}</span>
        <div class="user-area">
          <span class="user-name">{{ displayName }}</span>
          <el-tag :type="role === 'ADMIN' ? 'warning' : 'info'" size="small" effect="plain">
            {{ role === 'ADMIN' ? '管理员' : '普通用户' }}
          </el-tag>
          <el-button link type="primary" size="small" @click="openPassword">修改密码</el-button>
          <el-button link type="danger" size="small" @click="logout">退出</el-button>
        </div>
      </el-header>
      <el-main><router-view /></el-main>
    </el-container>
  </el-container>

  <el-dialog v-model="passwordVisible" title="修改密码" width="420px">
    <el-form label-width="80px">
      <el-form-item label="原密码">
        <el-input v-model="passwordForm.oldPassword" type="password" show-password />
      </el-form-item>
      <el-form-item label="新密码">
        <el-input v-model="passwordForm.newPassword" type="password" show-password />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="passwordVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="savePassword">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from './api'

const router = useRouter()
const displayName = ref('')
const role = ref('USER')
const passwordVisible = ref(false)
const saving = ref(false)
const passwordForm = reactive({ oldPassword: '', newPassword: '' })

onMounted(async () => {
  try {
    const me = await api.me()
    displayName.value = me.displayName || me.username
    role.value = me.role || 'USER'
  } catch (e) {
    // 拦截器已处理 401 跳转
  }
})

async function logout() {
  try {
    await api.logout()
  } finally {
    sessionStorage.removeItem('taskflow_logged_in')
    router.push('/login')
  }
}

function openPassword() {
  passwordForm.oldPassword = ''
  passwordForm.newPassword = ''
  passwordVisible.value = true
}

async function savePassword() {
  saving.value = true
  try {
    await api.changePassword({ ...passwordForm })
    ElMessage.success('密码已修改，请重新登录')
    passwordVisible.value = false
    sessionStorage.removeItem('taskflow_logged_in')
    router.push('/login')
  } finally {
    saving.value = false
  }
}
</script>

<style>
body { margin: 0; font-family: -apple-system, "Segoe UI", "Microsoft YaHei", sans-serif; }
.aside { background: #1f2430; }
.logo { height: 60px; line-height: 60px; text-align: center; color: #fff; font-weight: 600; letter-spacing: 1px; }
.header { display: flex; align-items: center; justify-content: space-between; background: #fff; border-bottom: 1px solid #e6e8eb; font-size: 16px; font-weight: 600; }
.user-area { display: flex; align-items: center; gap: 12px; font-size: 13px; font-weight: 400; }
.user-name { color: #606266; }
</style>
