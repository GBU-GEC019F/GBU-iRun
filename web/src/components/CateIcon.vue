<script setup>
defineProps({
  name: { type: String, default: 'other' },
  size: { type: [Number, String], default: 24 }
})
</script>

<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.7"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <template v-if="name === 'takeout'">
      <path d="M4 11.2h16a8 8 0 0 1-16 0Z" />
      <path d="M3 14.4h18" />
      <path d="M9.2 7.6c0-1.1.9-1.6.9-2.6" />
      <path d="M13.6 7.6c0-1.1.9-1.6.9-2.6" />
    </template>
    <template v-else-if="name === 'express'">
      <path d="M3.6 8.2 12 4l8.4 4.2v7.6L12 20l-8.4-4.2Z" />
      <path d="M3.6 8.2 12 12.4l8.4-4.2" />
      <path d="M12 12.4V20" />
    </template>
    <template v-else-if="name === 'water'">
      <path d="M7.4 4.6h9.2l-1.3 13.3a1.9 1.9 0 0 1-1.9 1.7h-2.8a1.9 1.9 0 0 1-1.9-1.7Z" />
      <path d="M8.1 9.3h7.8" />
      <path d="M13.2 4.6 14.6 2" />
    </template>
    <template v-else-if="name === 'market'">
      <path d="M2.8 4.6h2.3l2.2 9.5a1.8 1.8 0 0 0 1.8 1.4h7.4a1.8 1.8 0 0 0 1.7-1.3L20 8H6.2" />
      <circle cx="9.6" cy="19" r="1.4" />
      <circle cx="17.2" cy="19" r="1.4" />
      <path d="M11 11.3h5.4" />
    </template>
    <template v-else-if="name === 'other'">
      <path d="M12 3.6l1.9 4.7 4.7 1.9-4.7 1.9L12 16.8l-1.9-4.7L5.4 10.2l4.7-1.9Z" />
      <path d="M17.6 16.4l.8 2 2 .8-2 .8-.8 2-.8-2-2-.8 2-.8Z" />
    </template>
    <template v-else-if="name === 'home'">
      <path d="M4 10.6 12 4l8 6.6" />
      <path d="M6 9.8V19a1 1 0 0 0 1 1h10a1 1 0 0 0 1-1V9.8" />
      <path d="M10 20v-5.2h4V20" />
    </template>
    <template v-else-if="name === 'plus'">
      <circle cx="12" cy="12" r="8.6" />
      <path d="M12 8.2v7.6M8.2 12h7.6" />
    </template>
    <template v-else-if="name === 'list'">
      <rect x="4" y="4.4" width="16" height="15.2" rx="2.6" />
      <path d="M7.8 9.4h8.4M7.8 12.6h8.4M7.8 15.8h5.2" />
    </template>
    <template v-else-if="name === 'user'">
      <circle cx="12" cy="8.6" r="3.4" />
      <path d="M5.4 19.4c.6-3.1 3.3-4.7 6.6-4.7s6 1.6 6.6 4.7" />
    </template>
  </svg>
</template>
