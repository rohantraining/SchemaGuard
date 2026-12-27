import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
export default defineConfig({
  base: process.env.VITE_STANDALONE === 'true' ? './' : '/',
  plugins: [react()],
  server: { proxy: { '/api': 'http://localhost:8080' } }
});

