import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// /api 와 /ws 로 시작하는 요청은 Spring 서버(8080)로 넘긴다.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
      // 실시간 공동 편집 연결 (WebSocket)
      '/ws': { target: 'ws://localhost:8080', ws: true },
    },
  },
})
