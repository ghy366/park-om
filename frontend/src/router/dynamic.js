/**
 * 动态路由构建：把后端返回的菜单树转换为 Vue Router 路由
 * - 组件不存在时降级到「模块建设中」占位页，保证菜单可点、不白屏
 * - /screen 大屏单独挂在一级路由，不套用后台布局
 */
const viewModules = import.meta.glob('../views/**/*.vue')

const PlaceholderView = () => import('@/views/common/placeholder.vue')

function resolveComponent(component) {
  if (!component) {
    return PlaceholderView
  }
  // 兼容 "system/user" 与 "system/user/index" 两种写法
  const candidates = [`../views/${component}.vue`, `../views/${component}/index.vue`]
  for (const key of candidates) {
    if (viewModules[key]) {
      return viewModules[key]
    }
  }
  return PlaceholderView
}

export function buildDynamicRoutes(menus = []) {
  const layoutRoutes = []
  const rootRoutes = []

  const walk = (nodes) => {
    nodes.forEach((node) => {
      if (node.children && node.children.length) {
        walk(node.children)
        return
      }
      if (!node.path) {
        return
      }
      const route = {
        path: node.path,
        name: `menu-${node.id}`,
        component: resolveComponent(node.component),
        meta: {
          title: node.name,
          icon: node.icon,
          perm: node.permCode,
          menuId: node.id
        }
      }
      if (node.path === '/screen') {
        rootRoutes.push(route)
      } else {
        layoutRoutes.push(route)
      }
    })
  }

  walk(menus)
  return { layoutRoutes, rootRoutes }
}

/** 找到第一个可访问的菜单路径，登录后落地使用 */
export function firstMenuPath(menus = []) {
  for (const node of menus) {
    if (node.children && node.children.length) {
      const child = firstMenuPath(node.children)
      if (child) return child
    } else if (node.path) {
      return node.path
    }
  }
  return ''
}
