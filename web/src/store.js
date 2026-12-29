import { reactive } from 'vue'

const token = localStorage.getItem('gbu_token') || ''
const cachedUser = localStorage.getItem('gbu_user')

export const store = reactive({
  token,
  user: cachedUser ? JSON.parse(cachedUser) : null,
  runner: null,

  setLogin(data) {
    this.token = data.token
    this.user = {
      userId: data.userId,
      username: data.username,
      nickname: data.nickname,
      avatarUrl: data.avatarUrl
    }
    localStorage.setItem('gbu_token', data.token)
    localStorage.setItem('gbu_user', JSON.stringify(this.user))
  },

  setUser(info) {
    this.user = { ...(this.user || {}), ...info }
    localStorage.setItem('gbu_user', JSON.stringify(this.user))
  },

  setRunner(runner) {
    this.runner = runner
  },

  logout() {
    this.token = ''
    this.user = null
    this.runner = null
    localStorage.removeItem('gbu_token')
    localStorage.removeItem('gbu_user')
  },

  get logged() {
    return !!this.token
  }
})
