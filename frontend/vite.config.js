import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const backend = env.CAMPUS_BACKEND_URL || 'http://127.0.0.1:8091';
  const proxy = {
    // React/Vite 파일 외에는 기존 Spring 화면과 정적 파일을 그대로 전달한다.
    '^/(?!react(?:/|$)|@|src/|node_modules/)': {
      target: backend,
      changeOrigin: false,
    },
  };

  return {
    plugins: [react()],
    base: '/react/',
    build: { outDir: 'dist', emptyOutDir: true },
    server: {
      host: '127.0.0.1',
      port: 5173,
      strictPort: true,
      // API와 로그인 화면을 함께 전달해 같은 출처의 세션 쿠키를 사용한다.
      proxy,
    },
    preview: { host: '127.0.0.1', proxy },
  };
});
