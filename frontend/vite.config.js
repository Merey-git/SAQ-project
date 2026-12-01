import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

// Адрес backend для dev-прокси берётся из переменной окружения, а не прописывается в коде.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const backend = env.VITE_PROXY_TARGET || 'http://localhost:8080';
  return {
    plugins: [react()],
    server: {
      port: 5173,
      proxy: {
        '/api': backend,
        '/swagger-ui': backend,
        '/v3/api-docs': backend
      }
    },
    test: {
      environment: 'jsdom',
      globals: true,
      setupFiles: './src/test/setup.js',
      include: ['src/**/*.test.{js,jsx}']
    }
  };
});
