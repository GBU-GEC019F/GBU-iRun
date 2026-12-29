<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api'
import { store } from '../store'
import { categoryOf, money, shortTime, ORDER_STATUS, TASK_STATUS } from '../catalog'
import { toast, toastError } from '../toast'
import logoUrl from '../assets/logo.png'

const route = useRoute()
const tab = ref(route.query.tab === 'accepted' ? 'accepted' : 'published')
const published = ref([])
const accepted = ref([])
const loading = ref(false)
const fileInput = ref(null)
const pending = ref(null)

const runnerHint = computed(() => {
  if (!store.runner) return '你还不是跑腿员，可在「我的」页申请'
  if (store.runner.verifyStatus !== 2) return '跑腿员资质审核中，通过后即可接单'
  if (store.runner.isOnline !== 1) return '当前为离线状态，去「我的」页开启接单'
  return ''
})

async function load() {
  loading.value = true
  try {
    if (tab.value === 'published') {
      const page = await api.myTasks({ page: 1, size: 30 })
      published.value = (page && page.records) || []
    } else {
      const page = await api.myOrders({ page: 1, size: 30 })
      accepted.value = (page && page.records) || []
    }
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

function switchTab(next) {
  if (tab.value === next) return
  tab.value = next
  load()
}

async function cancelTask(task) {
  if (!confirm('确认取消这一单？托管费用将退回余额')) return
  try {
    await api.cancelTask(task.taskId, '暂时不需要了，取消订单')
    toast('已取消并退款', 'success')
    await load()
  } catch (e) {
    toastError(e)
  }
}

async function completeTask(task) {
  try {
    const order = await api.orderByTask(task.taskId)
    if (!order || !order.orderId) {
      toast('暂未查询到订单信息', 'error')
      return
    }
    if (!confirm('确认已收到物品并完成本单？')) return
    await api.confirm(order.orderId)
    toast('订单已完成，感谢使用', 'success')
    await load()
  } catch (e) {
    toastError(e)
  }
}

function pickProof(orderId, kind) {
  pending.value = { orderId, kind }
  if (fileInput.value) fileInput.value.click()
}

async function onFilePicked(event) {
  const file = event.target.files && event.target.files[0]
  event.target.value = ''
  const current = pending.value
  pending.value = null
  if (!current) return
  try {
    let urls = ['/api/imgs/default_avatar.jpg']
    if (file) {
      const url = await api.upload(file)
      if (url) urls = [url]
    }
    if (current.kind === 'pickup') {
      await api.pickup(current.orderId, urls)
      toast('已确认取货', 'success')
    } else {
      await api.deliver(current.orderId, urls)
      toast('已确认送达，等待发布者确认', 'success')
    }
    await load()
  } catch (e) {
    toastError(e)
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="hero" style="padding-bottom: 44px">
      <div class="hero-row">
        <img class="brand-logo" :src="logoUrl" alt="GBU" />
        <div>
          <div class="brand-title">我的订单</div>
          <div class="brand-sub">发布的任务 · 接的单，都在这里</div>
        </div>
      </div>
    </div>

    <div class="body">
      <div class="seg">
        <button class="seg-item" :class="{ active: tab === 'published' }" @click="switchTab('published')">
          我发布的
        </button>
        <button class="seg-item" :class="{ active: tab === 'accepted' }" @click="switchTab('accepted')">
          我接的单
        </button>
      </div>

      <div v-if="tab === 'accepted' && runnerHint" class="hint" style="margin: 0 2px 12px">{{ runnerHint }}</div>

      <div v-if="loading" class="loading">加载中...</div>

      <template v-else-if="tab === 'published'">
        <div v-if="!published.length" class="empty">
          <b>还没有发布过订单</b>
          去首页选一个地点，发布你的第一单
        </div>
        <div v-for="task in published" :key="task.taskId" class="task">
          <div class="task-top">
            <span class="badge-cate">{{ categoryOf(task).name }}</span>
            <span class="status-pill" :class="'st-' + task.status">{{ TASK_STATUS[task.status] || '处理中' }}</span>
          </div>
          <div class="route">
            <div class="route-row">
              <span class="dot from"></span>
              <span class="route-text">{{ task.pickupAddress || '取件点' }}</span>
            </div>
            <div class="route-row">
              <span class="dot to"></span>
              <span class="route-text">{{ task.deliveryAddress }}</span>
            </div>
          </div>
          <div v-if="task.publicDesc" class="task-desc">{{ task.publicDesc }}</div>
          <div class="task-bottom">
            <div>
              <div class="price"><small>¥</small>{{ money(task.reward) }}</div>
              <div class="task-meta">{{ shortTime(task.publishTime) }} 发布</div>
            </div>
            <div class="task-actions">
              <button v-if="task.status === 1" class="btn btn-sm btn-danger" @click="cancelTask(task)">取消订单</button>
              <button v-if="task.status === 4" class="btn btn-sm" @click="completeTask(task)">确认完成</button>
            </div>
          </div>
        </div>
      </template>

      <template v-else>
        <div v-if="!accepted.length" class="empty">
          <b>还没有接过单</b>
          去任务大厅看看，接下第一单
        </div>
        <div v-for="order in accepted" :key="order.orderId" class="task">
          <div class="task-top">
            <span class="badge-cate">{{ categoryOf(order).name }}</span>
            <span class="status-pill" :class="'st-' + order.orderStatus">
              {{ ORDER_STATUS[order.orderStatus] || '处理中' }}
            </span>
          </div>
          <div class="route">
            <div class="route-row">
              <span class="dot from"></span>
              <span class="route-text">{{ order.pickupAddress || '取件点' }}</span>
            </div>
            <div class="route-row">
              <span class="dot to"></span>
              <span class="route-text">{{ order.deliveryAddress }}</span>
            </div>
          </div>
          <div v-if="order.publicDesc" class="task-desc">{{ order.publicDesc }}</div>
          <div class="task-bottom">
            <div>
              <div class="price"><small>¥</small>{{ money(order.reward) }}</div>
              <div class="task-meta">{{ shortTime(order.acceptTime) }} 接单</div>
            </div>
            <div class="task-actions">
              <button v-if="order.orderStatus === 1" class="btn btn-sm" @click="pickProof(order.orderId, 'pickup')">
                确认取货
              </button>
              <button v-if="order.orderStatus === 2" class="btn btn-sm" @click="pickProof(order.orderId, 'deliver')">
                确认送达
              </button>
              <span v-if="order.orderStatus === 3" class="task-meta">等待发布者确认</span>
            </div>
          </div>
        </div>
      </template>
    </div>

    <input ref="fileInput" type="file" accept="image/*" style="display: none" @change="onFilePicked" />
  </div>
</template>
