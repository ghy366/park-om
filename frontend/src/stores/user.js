import { defineStore } from 'pinia'
import { login as loginApi, logout as logoutApi, getInfo } from '@/api/auth'
import { roleNumOf, filterMenuTree } from '@/config/roleMenu'

const TOKEN_KEY = 'park_om_token'
const USER_KEY = 'park_om_user'

function readToken() {
  return localStorage.getItem(TOKEN_KEY) || sessionStorage.getItem(TOKEN_KEY) || ''
}

function readUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || sessionStorage.getItem(USER_KEY) || 'null')
  } catch (e) {
    return null
  }
}

function persistToken(token, remember) {
  if (remember) {
    localStorage.setItem(TOKEN_KEY, token)
    sessionStorage.removeItem(TOKEN_KEY)
  } else {
    sessionStorage.setItem(TOKEN_KEY, token)
    localStorage.removeItem(TOKEN_KEY)
  }
}

function persistUser(user, remember) {
  const raw = JSON.stringify(user)
  if (remember) {
    localStorage.setItem(USER_KEY, raw)
    sessionStorage.removeItem(USER_KEY)
  } else {
    sessionStorage.setItem(USER_KEY, raw)
    localStorage.removeItem(USER_KEY)
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: readToken(),
    userInfo: readUser(),
    permissions: [],
    roles: [],
    roleNames: [],
    menus: [],
    /** 全量路由表（仅用于注册路由，侧边栏仍使用 menus） */
    routes: [],
    /** 动态路由是否已挂载 */
    loaded: false
  }),

  getters: {
    isLogin: (state) => !!state.token,
    roleCode: (state) => state.roles[0] || '',
    roleName: (state) => state.roleNames.join(' / '),
    realName: (state) => state.userInfo?.realName || state.userInfo?.username || '',
    avatar: (state) => state.userInfo?.avatar || '',
    isAdmin: (state) => state.roles.includes('ADMIN'),
    isManager: (state) => state.roles.includes('MANAGER'),
    isEngineer: (state) => state.roles.includes('ENGINEER'),
    isUser: (state) => state.roles.includes('USER'),
    /** 角色编号：1 系统管理员 / 2 园区管理员 / 3 运维工程师 / 4 普通用户 */
    roleNum: (state) => roleNumOf(state.roles),
    /** 按角色编号白名单过滤后的菜单（侧边栏与登录落地页使用） */
    visibleMenus: (state) => filterMenuTree(state.menus, roleNumOf(state.roles))
  },

  actions: {
    async login(form) {
      const res = await loginApi(form)
      const data = res.data
      this.token = data.token
      this.applyUser(data.userInfo)
      this.menus = data.menus || []
      this.loaded = false
      persistToken(data.token, data.rememberMe)
      persistUser(data.userInfo, data.rememberMe)
      return data
    },

    async fetchInfo() {
      const res = await getInfo()
      const data = res.data
      this.applyUser(data.userInfo)
      this.menus = data.menus || []
      this.routes = data.routes || data.menus || []
      this.loaded = true
      persistUser(data.userInfo, !!localStorage.getItem(TOKEN_KEY))
      return data
    },

    applyUser(userInfo) {
      this.userInfo = userInfo || null
      this.permissions = userInfo?.permissions || []
      this.roles = userInfo?.roleCodes || []
      this.roleNames = userInfo?.roleNames || []
    },

    async logout() {
      try {
        await logoutApi()
      } catch (e) {
        // 忽略登出接口异常，本地状态必须清理
      }
      this.clearAuth()
    },

    clearAuth() {
      this.token = ''
      this.userInfo = null
      this.permissions = []
      this.roles = []
      this.roleNames = []
      this.menus = []
      this.routes = []
      this.loaded = false
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      sessionStorage.removeItem(TOKEN_KEY)
      sessionStorage.removeItem(USER_KEY)
    },

    /** 按钮级权限判断（仅控制展示，鉴权以后端为准） */
    hasPermission(perm) {
      if (!perm) return true
      return this.permissions.includes(perm)
    },

    hasAnyPermission(perms = []) {
      if (!perms.length) return true
      return perms.some((p) => this.permissions.includes(p))
    }
  }
})
