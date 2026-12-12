import { createRouter, createWebHistory } from 'vue-router'
import StatusView from './views/StatusView.vue'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: StatusView },
    { path: '/m/:slug', component: () => import('./views/MonitorView.vue'), props: true },
    { path: '/admin', component: () => import('./views/AdminView.vue') },
  ],
})
