<script setup>
import { useRoute, useRouter } from 'vue-router'
import CateIcon from './CateIcon.vue'

const route = useRoute()
const router = useRouter()

const tabs = [
  { name: 'home', label: '首页', icon: 'home' },
  { name: 'publish', label: '下单', icon: 'plus' },
  { name: 'orders', label: '订单', icon: 'list' },
  { name: 'profile', label: '我的', icon: 'user' }
]

function go(tab) {
  if (route.name !== tab.name) router.push({ name: tab.name })
}
</script>

<template>
  <nav class="tabbar">
    <button
      v-for="tab in tabs"
      :key="tab.name"
      class="tab"
      :class="{ active: route.name === tab.name }"
      @click="go(tab)"
    >
      <CateIcon :name="tab.icon" :size="22" />
      <span>{{ tab.label }}</span>
    </button>
  </nav>
</template>
