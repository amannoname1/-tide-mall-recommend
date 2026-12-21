import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 网关地址默认 8090：8080 是 Spring Boot 默认端口，
// 本机其它项目（如 IDEA 里的 qk-management）会抢占它，
// 造成前端请求被别的应用拦截并返回 401（表现为"登录已过期"）。
// 可用环境变量覆盖：GATEWAY=http://localhost:8080 npm run dev
const gateway = process.env.GATEWAY || 'http://localhost:8090'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: gateway,
        changeOrigin: true
      }
    }
  }
})
