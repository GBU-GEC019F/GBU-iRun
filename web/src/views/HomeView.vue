<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { store } from '../store'
import { CATEGORIES, categoryOf, money, remainText } from '../catalog'
import CateIcon from '../components/CateIcon.vue'
import { toast, toastError } from '../toast'
import logoUrl from '../assets/logo.png'

const router = useRouter()
const tasks = ref([])
const loading = ref(false)
const filter = ref('all')

const nickname = computed(() => (store.user && store.user.nickname) || '同学')
const balance = computed(() => money(store.user && store.user.balance))
const runnerOnline = computed(() => store.runner && store.runner.isOnline === 1)

const shown = computed(() =>
  filter.value === 'all' ? tasks.value : tasks.value.filter((task) => categoryOf(task).id === filter.value)
)

async function loadTasks() {
  loading.value = true
  try {
    const page = await api.tasks({ page: 1, size: 30 })
    tasks.value = (page && page.records) || []
  } catch (e) {
    toastError(e)
  } finally {
    loading.value = false
  }
}

async function loadUser() {
  try {
    const info = await api.info()
    store.setUser({ ...info, userId: info.id })
  } catch (e) {
    /* 忽略 */
  }
  try {
    store.setRunner(await api.runnerProfile())
  } catch (e) {
    store.setRunner(null)
  }
}

function goPublish(cate) {
  router.push({ path: '/publish', query: { cate: cate.id } })
}

function isMine(task) {
  const uid = store.user && (store.user.userId || store.user.id)
  return uid && task.publisherId === uid
}

async function accept(task) {
  if (isMine(task)) {
    toast('不能接自己发布的任务', 'error')
    return
  }
  if (!store.runner) {
    toast('请先到「我的」页申请跑腿员', 'error')
    return
  }
  if (!confirm(`确认接下「${categoryOf(task).name}」这一单？`)) return
  try {
    await api.accept(task.taskId)
    toast('接单成功，请尽快前往取件', 'success')
    await loadTasks()
    router.push('/orders')
  } catch (e) {
    toastError(e)
  }
}

onMounted(() => {
  loadUser()
  loadTasks()
})
</script>

<template>
  <div class="page">
    <div class="hero">
      <div class="hero-row">
        <img class="brand-logo" :src="logoUrl" alt="GBU" />
        <div>
          <div class="brand-title">GBU 校园跑腿</div>
          <div class="brand-sub">北一门 · 水吧 · 湾畔小集</div>
        </div>
      </div>
      <div class="hero-greet">
        你好，{{ nickname }}
        <span>{{ runnerOnline ? '接单模式已开启，大厅订单可直接接' : '下单或接单，都由你决定' }}</span>
      </div>
      <div class="hero-balance">余额 <b>¥{{ balance }}</b></div>
    </div>

    <div class="body">
      <div class="sheet">
        <div class="section-title">选择跑腿地点</div>
        <div class="cates">
          <button v-for="cate in CATEGORIES" :key="cate.id" class="cate" @click="goPublish(cate)">
            <span class="cate-ico"><CateIcon :name="cate.id" :size="24" /></span>
            <span class="cate-name">{{ cate.name }}</span>
          </button>
        </div>
        <div class="hint" style="margin-top: 12px; text-align: center">
          点击地点即可发布该地点的跑腿订单
        </div>
      </div>

      <div class="section-head">
        <div class="section-title">任务大厅</div>
        <button class="link" @click="loadTasks">刷新</button>
      </div>

      <div class="chips" style="margin-bottom: 12px">
        <button class="chip" :class="{ active: filter === 'all' }" @click="filter = 'all'">全部</button>
        <button
          v-for="cate in CATEGORIES"
          :key="cate.id"
          class="chip"
          :class="{ active: filter === cate.id }"
          @click="filter = cate.id"
        >
          {{ cate.name }}
        </button>
      </div>

      <div v-if="loading" class="loading">正在加载任务...</div>
      <div v-else-if="!shown.length" class="empty">
        <b>暂时没有待接单任务</b>
        先发布一单，让同学帮你跑一趟吧
      </div>

      <template v-else>
      <div v-for="task in shown" :key="task.taskId" class="task">
        <div class="task-top">
          <span class="badge-cate">{{ categoryOf(task).name }}</span>
          <span class="task-meta">{{ remainText(task.expireTime) }}</span>
        </div>
        <div class="route">
          <div class="route-row">
            <span class="dot from"></span>
            <span class="route-text">{{ task.pickupAddress || categoryOf(task).pickup || '取件点' }}</span>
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
            <div class="task-meta">发布者：{{ task.publisherNickname || '同学' }}</div>
          </div>
          <button class="btn btn-sm" :disabled="isMine(task)" @click="accept(task)">
            {{ isMine(task) ? '我发布的' : '接单' }}
          </button>
        </div>
      </div>
      </template>
    </div>
  </div>
</template>
