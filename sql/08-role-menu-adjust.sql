-- =============================================================
-- 08. 菜单权限调整：普通用户不再显示「监控大屏」
-- 背景：监控大屏（perm_code = screen:view）依赖设备/告警/工单统计接口，
--       普通用户没有任何统计权限，进入后只能看到「无数据权限」占位。
--       因此从普通用户角色中移除该菜单，侧边栏与路由一并消失。
-- 幂等：可重复执行。
-- =============================================================

USE `park_om`;

DELETE rp FROM `sys_role_permission` rp
JOIN `sys_role` r ON r.`id` = rp.`role_id`
JOIN `sys_permission` p ON p.`id` = rp.`permission_id`
WHERE r.`role_code` = 'USER'
  AND p.`perm_code` = 'screen:view';

-- 校验：普通用户剩余可见菜单（perm_type = 2 为菜单）
SELECT p.`id` AS 权限ID, p.`perm_name` AS 菜单, p.`perm_code` AS 权限标识
FROM `sys_role_permission` rp
JOIN `sys_role` r ON r.`id` = rp.`role_id`
JOIN `sys_permission` p ON p.`id` = rp.`permission_id`
WHERE r.`role_code` = 'USER' AND p.`perm_type` = 2
ORDER BY p.`sort`;
