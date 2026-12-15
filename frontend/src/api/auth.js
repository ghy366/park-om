import request from './request'

/** 登录 */
export const login = (data) => request.post('/auth/login', data)

/** 退出登录 */
export const logout = () => request.post('/auth/logout')

/** 当前用户信息 + 动态菜单 */
export const getInfo = () => request.get('/auth/info')

/** 当前用户权限标识 */
export const getPermissions = () => request.get('/auth/permissions')

/** 修改密码 */
export const changePassword = (data) => request.put('/auth/password', data)
