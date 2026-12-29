import { reactive } from 'vue'

export const toasts = reactive([])

export function toast(message, type = 'info') {
  const id = Date.now() + Math.random()
  toasts.push({ id, message, type })
  setTimeout(() => {
    const index = toasts.findIndex((item) => item.id === id)
    if (index > -1) toasts.splice(index, 1)
  }, 2400)
}

export function toastError(error) {
  toast((error && error.message) || '操作失败', 'error')
}
