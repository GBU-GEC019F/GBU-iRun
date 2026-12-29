<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { store } from '../store'
import { toast, toastError } from '../toast'
import logoUrl from '../assets/logo.png'

const router = useRouter()
const form = reactive({ phone: '', code: '', username: '', password: '', confirm: '', sex: '男' })
const loading = ref(false)
const sending = ref(false)
const countdown = ref(0)

async function sendCode() {
  if (!/^1[3-9]\d{9}$/.test(form.phone)) {
    toast('请输入正确的手机号', 'error')
    return
  }
  sending.value = true
  try {
    await api.sendCode(form.phone, 'register')
    toast('验证码已发送', 'success')
    countdown.value = 60
    const timer = setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0) clearInterval(timer)
    }, 1000)
  } catch (e) {
    toastError(e)
  } finally {
    sending.value = false
  }
}

async function submit() {
  if (!form.phone || !form.code || !form.username.trim() || !form.password) {
    toast('请填写完整注册信息', 'error')
    return
  }
  if (form.password !== form.confirm) {
    toast('两次输入的密码不一致', 'error')
    return
  }
  if (form.password.length < 6) {
    toast('密码至少 6 位', 'error')
    return
  }
  loading.value = true
  try {
    const data = await api.register({
      phone: form.phone,
      code: form.code,
      username: form.username.trim(),
      password: form.password,
      sex: form.sex
    })
    store.setLogin(data)
    toast('注册成功，请先完成实名认证', 'success')
    router.replace('/profile')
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
    <div class="login-sub">注册新账号 · 下单与接单同一个账号</div>

    <div class="login-card">
      <h3>注册账号</h3>
      <div class="field">
        <label>手机号</label>
        <input v-model="form.phone" class="input" maxlength="11" placeholder="请输入手机号" />
      </div>
      <div class="field">
        <label>验证码</label>
        <div class="amount-row">
          <input v-model="form.code" class="input" maxlength="6" placeholder="6 位验证码" />
          <button class="btn btn-ghost btn-sm" :disabled="sending || countdown > 0" @click="sendCode">
            {{ countdown > 0 ? `${countdown}s` : '获取验证码' }}
          </button>
        </div>
      </div>
      <div class="field">
        <label>用户名</label>
        <input v-model="form.username" class="input" placeholder="登录用，注册后不可修改" autocomplete="username" />
      </div>
      <div class="field">
        <label>登录密码</label>
        <input v-model="form.password" class="input" type="password" placeholder="至少 6 位" />
      </div>
      <div class="field">
        <label>确认密码</label>
        <input v-model="form.confirm" class="input" type="password" placeholder="再次输入密码" @keyup.enter="submit" />
      </div>
      <div class="field">
        <label>性别</label>
        <div class="chips">
          <button class="chip" :class="{ active: form.sex === '男' }" @click="form.sex = '男'">男</button>
          <button class="chip" :class="{ active: form.sex === '女' }" @click="form.sex = '女'">女</button>
        </div>
      </div>
      <button class="btn btn-full" :disabled="loading" @click="submit">
        {{ loading ? '注册中...' : '注册并登录' }}
      </button>
      <div class="hint" style="margin-top: 12px; text-align: center">
        内测阶段不发真实短信，验证码由管理员统一提供
      </div>
      <button class="link" style="width: 100%; margin-top: 6px" @click="router.replace('/login')">
        已有账号？返回登录
      </button>
    </div>

    <div class="login-foot">GBU Campus Errands · 校园互助跑腿平台</div>
  </div>
</template>
