import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import { setLoginRedirect } from './utils/request'

const app = createApp(App)
const pinia = createPinia()

app.use(pinia).use(router).use(ElementPlus).mount('#app')

// 注册 401 处理器：使用 router.push 替代硬跳转，避免 SPA 状态丢失
setLoginRedirect(() => router.push('/login'))
