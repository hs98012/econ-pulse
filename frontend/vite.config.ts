import { fileURLToPath, URL } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

const BACKEND_URL = 'http://localhost:8080'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  server: {
    // 백엔드에 CORS를 추가하지 않고 같은 origin처럼 호출하기 위해 /api만 프록시한다.
    proxy: {
      '/api': { target: BACKEND_URL, changeOrigin: true },
    },
  },
})
