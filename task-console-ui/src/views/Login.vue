<template>
  <div class="login-page">
    <el-card class="login-card">
      <h2 class="title">TaskFlow 调度台</h2>
      <p class="subtitle">请登录后使用</p>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="0" @keyup.enter="submit">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名" prefix-icon="User" size="large" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="密码" prefix-icon="Lock"
                    size="large" show-password />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" size="large" style="width: 100%" :loading="loading" @click="submit">
            登录
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const router = useRouter()
const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    await api.login({ username: form.username, password: form.password })
    sessionStorage.setItem('taskflow_logged_in', '1')
    ElMessage.success('登录成功')
    const redirect = router.currentRoute.value.query.redirect
    router.push(redirect || '/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page { height: 100vh; display: flex; align-items: center; justify-content: center; background: #1f2430; }
.login-card { width: 380px; }
.title { text-align: center; margin: 0 0 6px; font-size: 20px; }
.subtitle { text-align: center; margin: 0 0 24px; color: #909399; font-size: 13px; }
</style>
