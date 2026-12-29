import axios from 'axios'
import { store } from './store'

const http = axios.create({ baseURL: '/api', timeout: 15000 })

http.interceptors.request.use((config) => {
  if (store.token) config.headers.authentication = store.token
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && body.code === 1) return body.data
    const msg = (body && body.msg) || '请求失败'
    return Promise.reject(new Error(msg))
  },
  (error) => {
    if (error.response && error.response.status === 401) {
      store.logout()
      if (!location.hash.startsWith('#/login')) location.hash = '#/login'
      return Promise.reject(new Error('登录已过期，请重新登录'))
    }
    const msg = (error.response && error.response.data && error.response.data.msg) || '网络异常，请稍后重试'
    return Promise.reject(new Error(msg))
  }
)

export const api = {
  login: (payload) => http.post('/user/login', { loginType: 1, ...payload }),
  register: (payload) => http.post('/user/register', payload),
  sendCode: (phone, operation = 'register') => http.post('/user/send', { phone, operation }),
  certify: (payload) => http.post('/user/certify', payload),
  payPasswordStatus: () => http.get('/user/pay-password/status'),
  setPayPassword: (payPassword) => http.put('/user/pay-password', { payPassword }),
  info: () => http.get('/user/info'),
  logout: () => http.post('/user/logout'),

  runnerProfile: () => http.get('/runner/profile'),
  runnerApply: () => http.post('/runner/apply'),
  runnerOnline: () => http.post('/runner/online'),
  runnerOffline: () => http.post('/runner/offline'),

  addresses: () => http.get('/user/address/list'),
  saveAddress: (payload) => http.post('/user/address/save', payload),
  recharge: (amount, payPassword) => http.post('/user/transactions/recharge', { amount, payPassword }),

  tasks: (params) => http.get('/task/list', { params }),
  myTasks: (params) => http.get('/task/mine', { params }),
  publish: (payload) => http.post('/task/publish', payload),
  cancelTask: (taskId, reason) => http.put(`/task/${taskId}/cancel`, { reason }),

  accept: (taskId) => http.post(`/order/accept/${taskId}`),
  myOrders: (params) => http.get('/order/mine', { params }),
  orderByTask: (taskId) => http.get(`/order/task/${taskId}`),
  pickup: (orderId, imageUrls) => http.post(`/order/${orderId}/pickup`, { imageUrls }),
  deliver: (orderId, imageUrls) => http.post(`/order/${orderId}/deliver`, { imageUrls }),
  confirm: (orderId) => http.post(`/order/${orderId}/confirm`),

  upload: (file) => {
    const form = new FormData()
    form.append('file', file)
    return http.post('/common/upload', form)
  }
}
