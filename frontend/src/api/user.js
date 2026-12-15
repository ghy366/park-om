import request from './request'

/** 用户分页 */
export const pageUsers = (params) => request.get('/system/users', { params })

/** 用户详情 */
export const getUser = (id) => request.get(`/system/users/${id}`)

/** 新增用户 */
export const createUser = (data) => request.post('/system/users', data)

/** 编辑用户 */
export const updateUser = (id, data) => request.put(`/system/users/${id}`, data)

/** 启用/禁用 */
export const updateUserStatus = (id, status) => request.put(`/system/users/${id}/status`, { status })

/** 分配角色 */
export const assignRoles = (id, roleIds) => request.put(`/system/users/${id}/roles`, { roleIds })

/** 重置密码 */
export const resetUserPassword = (id, newPassword) =>
  request.put(`/system/users/${id}/password`, newPassword ? { newPassword } : {})

/** 删除用户 */
export const deleteUser = (id) => request.delete(`/system/users/${id}`)

/** 角色下拉选项 */
export const roleOptions = () => request.get('/system/roles/options')
