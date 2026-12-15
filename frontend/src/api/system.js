import request from './request'

/** 角色列表 */
export const listRoles = () => request.get('/system/roles')

/** 角色下拉选项 */
export const roleOptions = () => request.get('/system/roles/options')

/** 全量权限列表（组树用） */
export const listAllPermissions = () => request.get('/system/roles/permissions')

/** 角色已分配权限 ID */
export const rolePermissionIds = (id) => request.get(`/system/roles/${id}/permissions`)

/** 新增角色 */
export const createRole = (data) => request.post('/system/roles', data)

/** 编辑角色 */
export const updateRole = (id, data) => request.put(`/system/roles/${id}`, data)

/** 删除角色 */
export const deleteRole = (id) => request.delete(`/system/roles/${id}`)

/** 保存角色权限 */
export const assignRolePermissions = (roleId, permissionIds) =>
  request.put('/system/roles/permissions', { roleId, permissionIds })

/** 操作日志分页 */
export const pageOperationLogs = (params) => request.get('/system/logs', { params })

/** 登录日志分页 */
export const pageLoginLogs = (params) => request.get('/system/logs/login', { params })

/** 系统配置列表 */
export const listConfigs = () => request.get('/system/configs')

/** 修改系统配置 */
export const updateConfig = (data) => request.put('/system/configs', data)
