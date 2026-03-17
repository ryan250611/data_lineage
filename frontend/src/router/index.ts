import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', redirect: '/dashboard' },
  { path: '/dashboard', component: () => import('../pages/DashboardPage.vue') },
  { path: '/lineage', component: () => import('../pages/LineageExplorerPage.vue') },
  { path: '/changes', component: () => import('../pages/ChangeCenterPage.vue') },
  { path: '/history', component: () => import('../pages/HistoryPage.vue') },
  { path: '/notifications', component: () => import('../pages/NotificationCenterPage.vue') }
]

export default createRouter({
  history: createWebHistory(),
  routes
})
