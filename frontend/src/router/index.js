import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { buildDynamicRoutes, firstMenuPath } from './dynamic'
import { isMenuPath, isMenuAllowed } from '@/config/roleMenu'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    name: 'Layout',
    component: () => import('@/layout/index.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/system/profile/index.vue'),
        meta: { title: '个人中心' }
      },
      {
        // 设备详情为二级页面，不进入侧边栏菜单，仍按权限守卫
        path: 'device/detail/:id',
        name: 'DeviceDetail',
        component: () => import('@/views/device/detail.vue'),
        meta: { title: '设备详情', perm: 'park:device:detail' }
      },
      {
        // 工单详情为二级页面，四类角色都可能进入（各自数据范围内）
        path: 'order/detail/:id',
        name: 'OrderDetail',
        component: () => import('@/views/order/detail/index.vue'),
        meta: { title: '工单详情', perm: 'order:detail' }
      },
      {
        // 告警详情为二级页面，按权限守卫（USER 无 alarm:detail）
        path: 'alarm/detail/:id',
        name: 'AlarmDetail',
        component: () => import('@/views/alarm/detail/index.vue'),
        meta: { title: '告警详情', perm: 'alarm:detail' }
      },
      {
        path: '403',
        name: 'Forbidden',
        component: () => import('@/views/error/403.vue'),
        meta: { title: '无访问权限' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/error/404.vue'),
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

let dynamicAdded = false
let addedRouteNames = []

function mountDynamicRoutes(menus) {
  const { layoutRoutes, rootRoutes } = buildDynamicRoutes(menus)
  addedRouteNames.forEach((name) => {
    if (router.hasRoute(name)) router.removeRoute(name)
  })
  layoutRoutes.forEach((route) => router.addRoute('Layout', route))
  rootRoutes.forEach((route) => router.addRoute(route))
  addedRouteNames = [...layoutRoutes, ...rootRoutes].map((route) => route.name)
  dynamicAdded = true
}

router.beforeEach(async (to) => {
  const userStore = useUserStore()
  document.title = to.meta.title
    ? `${to.meta.title} - 智慧园区网络运维工单系统`
    : '智慧园区网络运维工单系统'

  if (to.meta.public) {
    if (to.path === '/login' && userStore.isLogin) {
      return firstMenuPath(userStore.visibleMenus) || '/dashboard'
    }
    return true
  }

  if (!userStore.isLogin) {
    return { path: '/login', query: to.fullPath === '/' ? {} : { redirect: to.fullPath } }
  }

  // 刷新页面后重新拉取用户信息并挂载动态路由
  if (!userStore.loaded || !dynamicAdded) {
    try {
      await userStore.fetchInfo()
      mountDynamicRoutes(userStore.routes)
      // 路由刚注册，按路径重新匹配一次
      return { path: to.path, query: to.query, hash: to.hash, replace: true }
    } catch (e) {
      userStore.clearAuth()
      resetDynamicRoutes()
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  }

  // 角色编号白名单兜底：菜单页按 1-4 号角色限制，后端授权数据漂移时也不会越权展示
  if (isMenuPath(to.path) && !isMenuAllowed(userStore.roleNum, to.path)) {
    return '/403'
  }

  if (to.meta.perm && !userStore.hasPermission(to.meta.perm)) {
    return '/403'
  }

  return true
})

/** 退出登录时重置动态路由标记 */
export function resetDynamicRoutes() {
  addedRouteNames.forEach((name) => {
    if (router.hasRoute(name)) router.removeRoute(name)
  })
  addedRouteNames = []
  dynamicAdded = false
}

export default router
