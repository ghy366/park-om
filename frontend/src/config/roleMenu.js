/**
 * 角色编号 -> 可见菜单白名单（前端兜底层）
 *
 * 权限模型：后端 RBAC 按权限码（@PreAuthorize）鉴权，本文件只决定前端「看得见什么」，
 * 即使数据库授权数据漂移，前端也不会显示出越权菜单/路由。
 *
 * 角色编号与 sys_role.id 一致：
 *   1 系统管理员：全部菜单，但工程师工作台为工程师专属，不对管理员开放
 *   2 园区管理员：设备、告警、工单审查派发、园区资源、人员、数据统计、大屏
 *   3 运维工程师：工作台、我的工单、设备、告警、数据统计、大屏
 *   4 普通用户：首页、提交报修、我的工单、消息中心
 */

export const ROLE_NUM = { ADMIN: 1, MANAGER: 2, ENGINEER: 3, USER: 4 }

export const ROLE_NAME = { 1: '系统管理员', 2: '园区管理员', 3: '运维工程师', 4: '普通用户' }

/** 菜单白名单：allow 为允许的菜单路径；deny 为从“全部菜单”中排除的路径 */
const ROLE_MENU = {
  1: { deny: ['/order/workbench'] },
  2: {
    allow: [
      '/dashboard', '/screen', '/device/list', '/alarm/overview', '/alarm/list', '/alarm/rules',
      '/notification/center', '/order/dashboard', '/order/list', '/order/review',
      '/park/resource', '/engineer/list', '/statistics'
    ]
  },
  3: {
    allow: [
      '/dashboard', '/screen', '/device/list', '/alarm/overview', '/alarm/list',
      '/notification/center', '/order/dashboard', '/order/list', '/order/mine',
      '/order/workbench', '/statistics'
    ]
  },
  4: {
    allow: ['/dashboard', '/order/create', '/order/mine', '/notification/center']
  }
}

/** 系统全部菜单路径（含被排除的），用于区分“菜单页”与详情页 */
export const ALL_MENU_PATHS = new Set([
  ...ROLE_MENU[2].allow,
  ...ROLE_MENU[3].allow,
  ...ROLE_MENU[4].allow,
  ...ROLE_MENU[1].deny
])

/** 角色码数组 -> 角色编号（多角色时按 ADMIN > MANAGER > ENGINEER > USER 取第一个） */
export function roleNumOf(roleCodes = []) {
  const hit = ['ADMIN', 'MANAGER', 'ENGINEER', 'USER'].find((code) => roleCodes.includes(code))
  return hit ? ROLE_NUM[hit] : 0
}

export function isMenuPath(path) {
  return ALL_MENU_PATHS.has(path)
}

/** 判断某角色是否能看某个菜单页（非菜单路径如详情页、个人中心一律放行，由权限码守卫） */
export function isMenuAllowed(roleNum, path) {
  if (!isMenuPath(path)) return true
  const rule = ROLE_MENU[roleNum]
  if (!rule) return false
  if (rule.deny) return !rule.deny.includes(path)
  return rule.allow.includes(path)
}

/** 按角色编号过滤后端返回的菜单树（父目录无可见子菜单时一并隐藏） */
export function filterMenuTree(menus = [], roleNum) {
  return menus.reduce((acc, node) => {
    if (node.children && node.children.length) {
      const children = filterMenuTree(node.children, roleNum)
      if (children.length) acc.push({ ...node, children })
      return acc
    }
    if (node.path && isMenuAllowed(roleNum, node.path)) acc.push(node)
    return acc
  }, [])
}
