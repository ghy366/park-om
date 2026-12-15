-- =============================================================
-- 07. 未完成模块补齐：权限对齐检查
-- 背景：库里 sys_permission 的菜单权限码为旧命名
--       （park:engineer:list / system:role:list / system:log:list /
--        system:config:list / statistics:view），
--       后端接口的 @PreAuthorize 已统一对齐到以上实际存在的编码。
-- 本脚本确认管理员拥有全量权限（幂等，可重复执行）：
-- =============================================================

-- 系统管理员（role 1）拥有全部权限（与 02-init-data.sql 种子口径一致）
-- 例外：工程师工作台（/order/workbench）为工程师专属页面，不给管理员
DELETE rp FROM sys_role_permission rp
JOIN sys_permission p ON p.id = rp.permission_id
WHERE rp.role_id = 1;
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 1, id FROM sys_permission
WHERE path IS NULL OR path <> '/order/workbench';

-- 园区管理员（role 2）确认拥有运维人员(park:engineer:list, id 32)与数据分析(statistics:view, id 40)
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 2, id FROM sys_permission
WHERE id IN (32, 40)
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_permission rp
    WHERE rp.role_id = 2 AND rp.permission_id = sys_permission.id
  );
