<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { store } from '../store'
import { toast, toastError } from '../toast'
import logoUrl from '../assets/logo.png'

const router = useRouter()
const username = ref('')
const password = ref('')
const loading = ref(false)

async function loadProfile() {
  try {
    const info = await api.info()
    store.setUser({ ...info, userId: info.id })
  } catch (e) {
    /* 忽略：不影响进入首页 */
  }
  try {
    store.setRunner(await api.runnerProfile())
  } catch (e) {
    store.setRunner(null)
  }
}

async function submit() {
  if (!username.value.trim() || !password.value) {
    toast('请输入账号和密码', 'error')
    return
  }
  loading.value = true
  try {
    const data = await api.login({ username: username.value.trim(), password: password.value })
    store.setLogin(data)
    await loadProfile()
    toast('登录成功，欢迎回来', 'success')
    router.replace('/home')
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

</script>

<template>
  <div class="login">
    <img class="login-logo" :src="logoUrl" alt="GBU" />
    <div class="login-title">GBU 校园跑腿</div>
    <div class="login-sub">北一门 · 水吧 · 湾畔小集 · 一个账号既能下单也能接单</div>

    <div class="login-card">
      <h3>账号登录</h3>
      <div class="field">
        <label>账号</label>
        <input v-model="username" class="input" placeholder="请输入用户名" autocomplete="username" />
      </div>
      <div class="field">
        <label>密码</label>
        <input
          v-model="password"
          class="input"
          type="password"
          placeholder="请输入密码"
          autocomplete="current-password"
          @keyup.enter="submit"
        />
      </div>
      <button class="btn btn-full" :disabled="loading" @click="submit">
        {{ loading ? '登录中...' : '登录' }}
      </button>
      <button class="link" style="width: 100%; margin-top: 12px" @click="router.push('/register')">
        还没有账号？立即注册
      </button>
    </div>

    <div class="login-foot">GBU Campus Errands · 校园互助跑腿平台</div>
  </div>
</template>
