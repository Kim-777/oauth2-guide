import { resolve } from 'node:path'
import { defineConfig } from 'vite'

// 두 페이지(개념 가이드, Spring 실습)를 모두 빌드해요.
export default defineConfig({
  build: {
    rollupOptions: {
      input: {
        main: resolve(import.meta.dirname, 'index.html'),
        spring: resolve(import.meta.dirname, 'spring.html'),
      },
    },
  },
})
