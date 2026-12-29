import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 部署路径与后端静态资源目录保持一致：http://localhost:8080/api/site/
export default defineConfig({
  base: '/api/site/',
  plugins: [vue()],
  server: {
    port: 3002,
    proxy: {
      '/api/user': 'http://localhost:8080',
      '/api/task': 'http://localhost:8080',
      '/api/order': 'http://localhost:8080',
      '/api/runner': 'http://localhost:8080',
      '/api/common': 'http://localhost:8080',
      '/api/imgs': 'http://localhost:8080'
    }
  }
})
