import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// base '/admin/': built asset URLs become /admin/assets/…,
// matching Spring Boot serving dist from static/admin/ and AdminForwardController.
export default defineConfig({
  plugins: [react()],
  base: '/admin/',
  build: {
    outDir: 'dist',
  },
})
