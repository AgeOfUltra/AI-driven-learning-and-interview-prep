import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The proxy keeps frontend and API on the same site in dev,
// so the HttpOnly SameSite=Lax cookie works without CORS.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
      '/oauth2': 'http://localhost:8080',
    },
  },
})
