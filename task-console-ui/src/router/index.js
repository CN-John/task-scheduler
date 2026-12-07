import { createRouter, createWebHistory } from 'vue-router'
import Dashboard from '../views/Dashboard.vue'
import Jobs from '../views/Jobs.vue'
import Instances from '../views/Instances.vue'
import Dags from '../views/Dags.vue'
import Login from '../views/Login.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: Login, meta: { title: '登录', public: true } },
    { path: '/', redirect: '/dashboard' },
    { path: '/dashboard', component: Dashboard, meta: { title: '运行看板' } },
    { path: '/jobs', component: Jobs, meta: { title: '任务定义' } },
    { path: '/instances', component: Instances, meta: { title: '执行实例' } },
    { path: '/dags', component: Dags, meta: { title: 'DAG 编排' } }
  ]
})

// 未登录访问受保护页面时跳转登录页
router.beforeEach((to, from, next) => {
  const loggedIn = sessionStorage.getItem('taskflow_logged_in') === '1'
  if (!to.meta.public && !loggedIn) {
    next({ path: '/login', query: { redirect: to.fullPath } })
  } else {
    next()
  }
})

export default router
