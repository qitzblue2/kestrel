import { fileURLToPath, URL } from 'node:url'

import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vitest/config'

export default defineConfig({
	plugins: [vue()],
	resolve: {
		alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
	},
	clearScreen: false,
	server: { port: 1420, strictPort: true },
	envPrefix: ['VITE_', 'TAURI_'],
	build: {
		target: 'es2022',
		chunkSizeWarningLimit: 1500,
	},
	test: {
		environment: 'node',
		include: ['src/**/*.test.ts'],
	},
})
