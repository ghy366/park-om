-- =============================================================
-- 09. 菜单调整：管理员端移除「工程师工作台」
-- 背景：工程师工作台是工程师专属工作界面，管理员进入后只能看到空数据
--       （待接单/处理中/待验收全为 0），因此：
--       1) 工作台菜单改用独立页面权限 order:workbench（原复用按钮权限 order:accept）；
--       2) 从管理员角色中移除该菜单，侧边栏不再出现，直接访问 /order/workbench 会 403。
-- 工程师（ENGINEER）保留 93 号权限，不受影响。
-- 幂等：可重复执行。
-- =============================================================

USE `park_om`;

-- 1. 页面菜单使用独立权限标识，避免与「工程师接单」按钮权限混用
UPDATE `sys_permission`
SET `perm_code` = 'order:workbench'
WHERE `id` = 93
  AND `path` = '/order/workbench'
  AND `perm_code` <> 'order:workbench';

-- 2. 管理员不再拥有工程师工作台菜单
DELETE rp FROM `sys_role_permission` rp
JOIN `sys_role` r ON r.`id` = rp.`role_id`
JOIN `sys_permission` p ON p.`id` = rp.`permission_id`
WHERE r.`role_code` = 'ADMIN'
  AND p.`path` = '/order/workbench';

-- 3. 校验：该菜单仅工程师角色持有
SELECT r.`role_code` AS 角色, p.`perm_name` AS 菜单, p.`perm_code` AS 权限标识
FROM `sys_role_permission` rp
JOIN `sys_role` r ON r.`id` = rp.`role_id`
JOIN `sys_permission` p ON p.`id` = rp.`permission_id`
WHERE p.`path` = '/order/workbench'
ORDER BY r.`id`;
