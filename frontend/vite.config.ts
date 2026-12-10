import vue from '@vitejs/plugin-vue'
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  const { COUPLET_LOCAL_API_TARGET, COUPLET_API_TARGET } = loadEnv(mode, '.', 'COUPLET_')
  const proxy = {
    '/api': COUPLET_LOCAL_API_TARGET || COUPLET_API_TARGET || 'http://127.0.0.1:8080',
  }

  return {
    plugins: [vue()],
    server: { host: '127.0.0.1', proxy },
    preview: { proxy },
  }
})
