import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { specStudioApiPlugin } from './server/apiMiddleware.mjs';

export default defineConfig({
  plugins: [react(), specStudioApiPlugin()],
  server: {
    port: 5175,
  },
  preview: {
    port: 5175,
  },
});
