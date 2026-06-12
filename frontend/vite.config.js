import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(({ mode }) => {
	const env = loadEnv(mode, process.cwd(), '')
	const apiTarget = env.VITE_API_TARGET || 'http://localhost:8081'

	return {
		plugins: [vue()],
		server: {
			proxy: {
				'/api': {
					target: apiTarget,
					changeOrigin: true,
				},
			},
		},
		build: {
			rollupOptions: {
				output: {
					manualChunks: {
						'element-plus': ['element-plus'],
						'echarts': ['echarts'],
						'vue-vendor': ['vue', 'vue-router'],
					},
				},
			},
		},
	}
})
