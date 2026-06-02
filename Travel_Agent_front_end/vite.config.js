import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig({
    plugins: [
        vue(),
        vueDevTools(),
    ],
    resolve: {
        alias: {
            '@': fileURLToPath(new URL('./src', import.meta.url))
        },
    },
    // --- 新增代理配置开始 ---
    server: {
        proxy: {
            '/api': {
                target: 'http://localhost:8080',
                changeOrigin: true,
                timeout: 0,
                proxyTimeout: 0,
                configure: (proxy) => {
                    proxy.on('proxyRes', (proxyRes, req) => {
                        const url = req.url || '';
                        const ct = String(proxyRes.headers['content-type'] || '');
                        if (url.includes('/stream') || ct.includes('text/event-stream')) {
                            proxyRes.headers['cache-control'] = 'no-cache, no-transform';
                            proxyRes.headers['x-accel-buffering'] = 'no';
                        }
                    });
                },
            },
        },
    }
    // --- 新增代理配置结束 ---
})