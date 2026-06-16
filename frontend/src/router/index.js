import { createRouter, createWebHistory } from 'vue-router'
import { getStoredUser } from '../utils/request'

const routes = [
  { path: '/', redirect: '/dashboard' },
  { path: '/login', component: () => import('../views/Login.vue'), meta: { public: true } },
  { path: '/dashboard', component: () => import('../views/Dashboard.vue') },
  { path: '/stocks', component: () => import('../views/StockPool.vue') },
  { path: '/market', component: () => import('../views/MarketOverview.vue') },
  { path: '/watchlist', component: () => import('../views/Watchlist.vue') },
  { path: '/collect', component: () => import('../views/CollectTasks.vue') },
  { path: '/factors', component: () => import('../views/FactorRank.vue') },
  { path: '/quality', component: () => import('../views/DataQuality.vue') },
  { path: '/foundation', component: () => import('../views/FoundationCenter.vue'), meta: { roles: ['ADMIN'] } },
  { path: '/system', component: () => import('../views/SystemOps.vue'), meta: { roles: ['ADMIN'] } },
  { path: '/screener', component: () => import('../views/Screener.vue') },
  { path: '/research', component: () => import('../views/ResearchCenter.vue') },
  { path: '/enhancement', component: () => import('../views/EnhancementCenter.vue') },
  { path: '/agent', component: () => import('../views/AgentCenter.vue'), meta: { roles: ['ADMIN', 'RESEARCHER'] } },
  { path: '/profile', component: () => import('../views/Profile.vue') },
  { path: '/board', component: () => import('../views/Board.vue') },
  { path: '/sentiment', component: () => import('../views/Sentiment.vue') },
  { path: '/heatmap', component: () => import('../views/SectorHeatmap.vue') },
  { path: '/industry-chain', component: () => import('../views/IndustryChain.vue') },
  { path: '/stock-analysis', component: () => import('../views/StockAnalysis.vue') },
  { path: '/capital-flow', component: () => import('../views/CapitalFlow.vue') },
  { path: '/opportunities', component: () => import('../views/Opportunities.vue') },
  { path: '/datasource-health', component: () => import('../views/DataSourceHealth.vue') },
  { path: '/cron-jobs', component: () => import('../views/CronJobs.vue') },
  { path: '/alerts', component: () => import('../views/Alerts.vue') },
  { path: '/settings', component: () => import('../views/Settings.vue'), meta: { roles: ['ADMIN'] } }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const user = getStoredUser()
  if (to.meta.public) {
    next()
    return
  }
  if (!user) {
    next('/login')
    return
  }
  const roles = to.meta.roles || []
  if (roles.length > 0 && !roles.includes(user.roleName)) {
    next('/dashboard')
    return
  }
  next()
})

export default router
