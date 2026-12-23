import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: { proxy: { '/api': 'http://localhost:8080' } },
  // Letras embutidas no CSS seriam bloqueadas pela política de segurança do site.
  build: { assetsInlineLimit: 0 },
});
