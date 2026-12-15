/**
 * 侧边栏菜单辅助
 * 菜单数据来自后端 /auth/info 返回的权限菜单树，前端不再维护静态菜单配置，
 * 避免出现「前端隐藏但后端未校验」的伪权限控制。
 */

/** 后端菜单节点 -> 视图节点 */
export function normalizeMenus(menus = []) {
  return menus.map((menu) => ({
    key: String(menu.id),
    title: menu.name,
    icon: menu.icon || (menu.type === 1 ? 'Folder' : 'Document'),
    path: menu.path,
    children: menu.children && menu.children.length ? normalizeMenus(menu.children) : null
  }))
}

/** 查找某个路由所属的一级菜单名称（面包屑使用） */
export function findParentTitle(menus = [], path) {
  for (const menu of menus) {
    if (menu.children && menu.children.some((child) => child.path === path)) {
      return menu.title
    }
  }
  return ''
}
