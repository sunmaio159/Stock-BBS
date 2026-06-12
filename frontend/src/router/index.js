import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/dashboard' },
    { path: '/dashboard', component: () => import('../views/Dashboard.vue') },
    { path: '/profile', component: () => import('../views/Profile.vue') },
    { path: '/board', component: () => import('../views/Board.vue') },
    { path: '/sentiment', component: () => import('../views/Sentiment.vue') },
    { path: '/alerts', component: () => import('../views/Alerts.vue') },
    { path: '/settings', component: () => import('../views/Settings.vue') }
  ]
})

export default router
