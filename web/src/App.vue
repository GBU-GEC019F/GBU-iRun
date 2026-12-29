<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import TabBar from './components/TabBar.vue'
import { toasts } from './toast'

const route = useRoute()
const showTab = computed(() => route.meta.tab !== false && route.name !== 'login')
</script>

<template>
  <router-view />
  <TabBar v-if="showTab" />
  <div class="toasts">
    <div v-for="item in toasts" :key="item.id" class="toast" :class="item.type">
      {{ item.message }}
    </div>
  </div>
</template>
