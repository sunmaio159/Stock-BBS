import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'
import path from 'path'

export default defineConfig(({ mode }) => {
	const env = loadEnv(mode, process.cwd(), '')
	const apiTarget = env.VITE_API_TARGET || 'http://localhost:8081'

	return {
		plugins: [
			vue(),
			AutoImport({
				resolvers: [ElementPlusResolver()],
			}),
			Components({
				resolvers: [ElementPlusResolver()],
			}),
		],
		resolve: {
			alias: {
				'@': path.resolve(__dirname, 'src'),
			},
		},
		server: {
			proxy: {
				'/api': {
					target: apiTarget,
					changeOrigin: true,
				},
			},
		},
		build: {
			cssCodeSplit: true,
			chunkSizeWarningLimit: 800,
			rollupOptions: {
				output: {
					manualChunks: {
						'element-plus': ['element-plus'],
						'echarts': ['echarts'],
						'vue-vendor': ['vue', 'vue-router', 'pinia'],
						'utils-vendor': ['axios', 'lodash-es'],
					},
				},
			},
			minify: 'terser',
			terserOptions: {
				compress: {
					drop_console: true,
					drop_debugger: true,
				},
			},
		},
	}
})
