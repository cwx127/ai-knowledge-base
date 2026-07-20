import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  build: {
    rollupOptions: {
      output: {
        manualChunks: {
          vue: ['vue'],
          storage: ['dexie'],
          markdown: ['marked', 'dompurify'],
          icons: ['@lucide/vue'],
          three: ['three'],
          graph3d: ['3d-force-graph', 'three-spritetext'],
        },
      },
    },
  },
})
