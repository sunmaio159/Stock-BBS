<template>
  <div v-if="route.path === '/login'">
    <router-view />
  </div>
  <el-container v-else class="app-shell">
    <el-aside class="side" :width="isMobile ? '100%' : '240px'">
      <div class="brand-wrap">
        <div class="brand-badge">Stock BBS</div>
        <div class="brand">东方财富股吧监控看板</div>
        <div class="brand-subtitle">聚合监控、采集与情感分析</div>
        <div class="user-box">
          <div class="user-name">{{ currentUser.displayName || currentUser.username || '未登录' }}</div>
          <div class="user-role">{{ currentUser.roleName || '-' }}</div>
          <el-button size="small" text @click="handleLogout">退出</el-button>
        </div>
      </div>

      <div v-if="isMobile" class="mobile-nav">
        <router-link v-for="item in visibleNavItems" :key="item.path" :to="item.path" class="mobile-nav-item" :class="{ active: route.path === item.path }">
          {{ item.label }}
        </router-link>
      </div>

      <el-menu v-else :default-active="route.path" router mode="vertical" class="nav-menu">
        <el-menu-item v-for="item in visibleNavItems" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon><span>{{ item.label }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>
    <el-main class="main">
      <div class="main-inner">
        <router-view />
      </div>
    </el-main>
  </el-container>
</template>

<script setup>
import { onMounted, onBeforeUnmount, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { House, Document, Histogram, Setting, DataAnalysis, Bell, Grid, TrendCharts, Operation } from '@element-plus/icons-vue'
import { getCurrentUser } from './api/auth'
import { useUserStore } from './stores/user'
import { useAppStore } from './stores/app'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const appStore = useAppStore()
const currentUser = computed(() => userStore.user || { roleName: 'READONLY' })
const navItems = [
  { path: '/dashboard', label: '监控总览', icon: House },
  { path: '/stocks', label: '股票池', icon: Grid },
  { path: '/market', label: '行情总览', icon: TrendCharts },
  { path: '/watchlist', label: '自选股监控', icon: TrendCharts },
  { path: '/collect', label: '任务中心', icon: Operation },
  { path: '/factors', label: '指标排行', icon: Histogram },
  { path: '/quality', label: '数据质量', icon: Operation },
  { path: '/foundation', label: '平台地基', roles: ['ADMIN'], icon: Operation },
  { path: '/system', label: '系统运维', roles: ['ADMIN'], icon: Operation },
  { path: '/screener', label: '选股器', icon: TrendCharts },
  { path: '/research', label: '投研中心', icon: DataAnalysis },
  { path: '/enhancement', label: '增强中心', icon: TrendCharts },
  { path: '/agent', label: 'Agent 分析', roles: ['ADMIN', 'RESEARCHER'], icon: DataAnalysis },
  { path: '/profile', label: '股票画像', icon: DataAnalysis },
  { path: '/stock-analysis', label: '个股分析', icon: DataAnalysis },
  { path: '/capital-flow', label: '资金流向', icon: TrendCharts },
  { path: '/opportunities', label: '机会发现', icon: Histogram },
  { path: '/datasource-health', label: '数据源健康', icon: Operation },
  { path: '/cron-jobs', label: '定时任务', icon: Operation },
  { path: '/board', label: '采集看板', icon: Document },
  { path: '/sentiment', label: '情感分析', icon: Histogram },
  { path: '/heatmap', label: '板块热力图', icon: Histogram },
  { path: '/industry-chain', label: '产业链图谱', icon: TrendCharts },
  { path: '/alerts', label: '告警中心', icon: Bell },
  { path: '/settings', label: '系统设置', roles: ['ADMIN'], icon: Setting }
]
const visibleNavItems = computed(() =>
  navItems.filter((item) => !item.roles || userStore.hasRole(...item.roles))
)
const isMobile = computed(() => appStore.isMobile)

onMounted(async () => {
  window.addEventListener('resize', appStore.updateViewport)
  if (route.path !== '/login') {
    await userStore.fetchUser()
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', appStore.updateViewport)
})

async function handleLogout() {
  await userStore.logout()
  await router.push('/login')
}
</script>

<style>
:root {
  color-scheme: light;
  --page-bg: linear-gradient(180deg, #eef5ff 0%, #f7faff 55%, #f5f7fb 100%);
  --panel-bg: linear-gradient(180deg, #07162c 0%, #0b1d36 100%);
  --panel-border: rgba(255, 255, 255, 0.1);
  --text-primary: #0f172a;
  --text-secondary: #475569;
  --card-radius: 18px;
  --card-shadow: 0 16px 42px rgba(15, 23, 42, 0.1);
}

html, body, #app {
  height: 100%;
  margin: 0;
}

body {
  background: var(--page-bg);
  color: var(--text-primary);
  font-family: Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
}

* {
  box-sizing: border-box;
}

.app-shell {
  min-height: 100%;
}

.side {
  background: var(--panel-bg);
  color: white;
  border-right: 1px solid var(--panel-border);
  box-shadow: 10px 0 30px rgba(2, 6, 23, 0.18);
}

.brand-wrap {
  padding: 24px 20px 18px;
}

.brand-badge {
  display: inline-flex;
  align-items: center;
  padding: 6px 12px;
  border-radius: 999px;
  background: linear-gradient(90deg, rgba(56, 189, 248, 0.28), rgba(59, 130, 246, 0.18));
  color: #e0f2fe;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
  margin-bottom: 12px;
}

.brand {
  font-size: 24px;
  font-weight: 800;
  line-height: 1.3;
  color: #ffffff;
  text-shadow: 0 4px 16px rgba(0, 0, 0, 0.2);
}

.brand-subtitle {
  margin-top: 8px;
  color: rgba(255, 255, 255, 0.72);
  font-size: 13px;
  line-height: 1.6;
}

.user-box {
  margin-top: 18px;
  padding: 12px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.08);
}

.user-name {
  font-weight: 700;
}

.user-role {
  color: rgba(255, 255, 255, 0.72);
  font-size: 12px;
  margin: 4px 0 6px;
}

.mobile-nav {
  display: flex;
  gap: 8px;
  padding: 0 16px 14px;
  overflow-x: auto;
}

.mobile-nav-item {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 104px;
  padding: 11px 16px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.92);
  text-decoration: none;
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
  border: 1px solid rgba(255, 255, 255, 0.08);
}

.mobile-nav-item.active {
  background: linear-gradient(90deg, #2563eb, #38bdf8);
  color: #ffffff;
  box-shadow: 0 12px 24px rgba(37, 99, 235, 0.28);
}

.nav-menu {
  border-right: none;
  background: transparent;
}

.nav-menu .el-menu-item {
  margin: 8px 12px;
  border-radius: 14px;
  min-height: 48px;
  font-weight: 700;
  color: rgba(255, 255, 255, 0.82);
}

.nav-menu .el-menu-item.is-active {
  background: linear-gradient(90deg, #1d4ed8, #38bdf8);
  color: #ffffff;
  box-shadow: 0 12px 24px rgba(29, 78, 216, 0.3);
}

.main {
  background: transparent;
  padding: 24px;
}

.main-inner {
  max-width: 1280px;
  margin: 0 auto;
}

@media (max-width: 768px) {
  .app-shell {
    flex-direction: column;
  }

  .side {
    width: 100% !important;
    box-shadow: none;
  }

  .brand-wrap {
    padding: 16px 16px 8px;
  }

  .brand {
    font-size: 18px;
  }

  .brand-subtitle {
    font-size: 12px;
  }

  .main {
    padding: 12px;
  }
}
</style>
