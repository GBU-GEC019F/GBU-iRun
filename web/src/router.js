import { createRouter, createWebHashHistory } from 'vue-router'
import { store } from './store'

const router = createRouter({
  history: createWebHashHistory('/api/site/'),
  routes: [
    { path: '/', redirect: '/home' },
    { path: '/login', name: 'login', component: () => import('./views/LoginView.vue'), meta: { tab: false } },
    { path: '/register', name: 'register', component: () => import('./views/RegisterView.vue'), meta: { tab: false } },
    { path: '/home', name: 'home', component: () => import('./views/HomeView.vue') },
    { path: '/publish', name: 'publish', component: () => import('./views/PublishView.vue') },
    { path: '/orders', name: 'orders', component: () => import('./views/OrdersView.vue') },
    { path: '/profile', name: 'profile', component: () => import('./views/ProfileView.vue') }
  ]
})

router.beforeEach((to) => {
  if (!store.logged && to.path !== '/login' && to.path !== '/register') return '/login'
  if (store.logged && (to.path === '/login' || to.path === '/register')) return '/home'
  return true
})

export default router
