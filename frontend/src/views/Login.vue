<template>
  <div class="login-page">
    <el-card class="login-card" shadow="hover">
      <div class="title">Stock-BBS 登录</div>
      <div class="subtitle">请输入用户名和密码登录系统</div>
      <el-form @submit.prevent>
        <el-form-item>
          <el-input v-model="username" placeholder="用户名" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="password" placeholder="密码" show-password @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" :loading="loading" class="login-btn" @click="submit">登录</el-button>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '../api/auth'
import { saveAuth } from '../utils/request'

const router = useRouter()
const username = ref('')
const password = ref('')
const loading = ref(false)

async function submit() {
  if (!username.value || !password.value) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const result = await login(username.value, password.value)
    if (result.status === 'FAILED' || result.status === 'LOCKED') {
      ElMessage.error(result.message || '登录失败')
      return
    }
    saveAuth(result)
    ElMessage.success('登录成功')
    await router.push('/dashboard')
  } catch (error) {
    ElMessage.error(error?.response?.data?.message || '登录失败，请检查网络连接')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(180deg, #eef5ff 0%, #f7faff 55%, #f5f7fb 100%);
}
.login-card {
  width: 420px;
  border-radius: 20px;
  border: none;
}
.title {
  font-size: 28px;
  font-weight: 800;
  color: #0f172a;
  margin-bottom: 10px;
}
.subtitle {
  color: #64748b;
  font-size: 13px;
  line-height: 1.6;
  margin-bottom: 18px;
}
.login-btn {
  width: 100%;
}
</style>
