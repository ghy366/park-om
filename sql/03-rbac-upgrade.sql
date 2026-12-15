-- =============================================================
-- 智慧园区网络运维工单系统
-- 第三阶段：权限标识规范化 + RBAC 数据补齐
-- 可重复执行（幂等）
-- =============================================================

USE `park_om`;

-- -------------------------------------------------------------
-- 1. 统一权限标识命名规范
--    模块:资源:动作  例如 system:user:list / park:device:add
-- -------------------------------------------------------------
UPDATE `sys_permission` SET `perm_code` = 'park:device:list'   WHERE `perm_code` = 'device:view';
UPDATE `sys_permission` SET `perm_code` = 'park:device:add'    WHERE `perm_code` = 'device:add';
UPDATE `sys_permission` SET `perm_code` = 'park:device:edit'   WHERE `perm_code` = 'device:edit';
UPDATE `sys_permission` SET `perm_code` = 'park:device:delete' WHERE `perm_code` = 'device:delete';

UPDATE `sys_permission` SET `perm_code` = 'alarm:list'         WHERE `perm_code` = 'alarm:view';
UPDATE `sys_permission` SET `perm_code` = 'alarm:handle'       WHERE `perm_code` = 'alarm:handle';

UPDATE `sys_permission` SET `perm_code` = 'order:list'         WHERE `perm_code` = 'order:view';
UPDATE `sys_permission` SET `perm_code` = 'order:review'       WHERE `perm_code` = 'order:audit';
UPDATE `sys_permission` SET `perm_code` = 'order:process'      WHERE `perm_code` = 'order:handle';

UPDATE `sys_permission` SET `perm_code` = 'park:building:list'  WHERE `perm_code` = 'park:view';
UPDATE `sys_permission` SET `perm_code` = 'park:engineer:list'  WHERE `perm_code` = 'engineer:view';

UPDATE `sys_permission` SET `perm_code` = 'system:user:list'   WHERE `perm_code` = 'user:view';
UPDATE `sys_permission` SET `perm_code` = 'system:user:add'    WHERE `perm_code` = 'user:add';
UPDATE `sys_permission` SET `perm_code` = 'system:user:edit'   WHERE `perm_code` = 'user:edit';
UPDATE `sys_permission` SET `perm_code` = 'system:user:delete' WHERE `perm_code` = 'user:delete';
UPDATE `sys_permission` SET `perm_code` = 'system:role:list'   WHERE `perm_code` = 'role:view';
UPDATE `sys_permission` SET `perm_code` = 'system:log:list'    WHERE `perm_code` = 'log:view';
UPDATE `sys_permission` SET `perm_code` = 'system:config:list' WHERE `perm_code` = 'config:list' OR `perm_code` = 'config:view';

-- -------------------------------------------------------------
-- 2. 补齐第三阶段需要的按钮级权限
-- -------------------------------------------------------------
INSERT INTO `sys_permission` (`id`, `parent_id`, `perm_name`, `perm_code`, `perm_type`, `path`, `component`, `icon`, `sort`, `visible`, `status`)
VALUES
(67, 51, '启用/禁用用户', 'system:user:status', 3, NULL, NULL, NULL, 4, 1, 1),
(68, 51, '重置密码',     'system:user:reset',  3, NULL, NULL, NULL, 5, 1, 1),
(69, 52, '角色编辑',     'system:role:edit',   3, NULL, NULL, NULL, 1, 1, 1),
(70, 52, '权限分配',     'system:role:assign', 3, NULL, NULL, NULL, 2, 1, 1)
ON DUPLICATE KEY UPDATE `perm_name` = VALUES(`perm_name`), `parent_id` = VALUES(`parent_id`), `sort` = VALUES(`sort`);

-- -------------------------------------------------------------
-- 3. 超级管理员拥有全部权限（含后续阶段新增的权限）
--    例外：工程师工作台（/order/workbench）为工程师专属页面，不给管理员
-- -------------------------------------------------------------
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 1, p.`id` FROM `sys_permission` p
WHERE (p.`path` IS NULL OR p.`path` <> '/order/workbench')
  AND NOT EXISTS (
    SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = 1 AND rp.`permission_id` = p.`id`
);

-- -------------------------------------------------------------
-- 4. 一致性校验
-- -------------------------------------------------------------
-- 4.1 每个角色都必须能看到「智慧园区监控」首页，否则登录后无可落地页面
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id` FROM `sys_role` r
JOIN `sys_permission` p ON p.`perm_code` = 'dashboard:view'
WHERE r.`deleted` = 0 AND r.`status` = 1
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

-- 4.2 运维工程师必须拥有「接单、维修」权限
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id` FROM `sys_role` r
JOIN `sys_permission` p ON p.`perm_code` IN ('order:accept', 'order:process', 'order:mine')
WHERE r.`role_code` = 'ENGINEER' AND r.`deleted` = 0
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

-- 4.3 园区管理员必须拥有「审核、派单、验收」权限
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id` FROM `sys_role` r
JOIN `sys_permission` p ON p.`perm_code` IN ('order:review', 'order:dispatch', 'order:verify')
WHERE r.`role_code` = 'MANAGER' AND r.`deleted` = 0
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

-- 4.4 普通用户必须拥有「报修、我的工单、验收、评价」权限
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id` FROM `sys_role` r
JOIN `sys_permission` p ON p.`perm_code` IN ('order:create', 'order:mine', 'order:verify', 'order:evaluate')
WHERE r.`role_code` = 'USER' AND r.`deleted` = 0
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

-- -------------------------------------------------------------
-- 5. 演示用的禁用账号（验证「禁用账号无法登录」）
-- -------------------------------------------------------------
UPDATE `sys_user` SET `status` = 0, `remark` = '已离职，账号停用（用于禁用账号登录测试）'
WHERE `username` = 'user3';

SELECT r.`role_code` AS 角色, COUNT(rp.`permission_id`) AS 权限数
FROM `sys_role` r LEFT JOIN `sys_role_permission` rp ON r.`id` = rp.`role_id`
GROUP BY r.`role_code` ORDER BY r.`id`;

SELECT `perm_code` AS 权限标识 FROM `sys_permission` WHERE `perm_code` LIKE 'system:%' ORDER BY `id`;
