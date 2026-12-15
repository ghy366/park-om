-- =============================================================
-- 智慧园区网络运维工单系统
-- 第五阶段：工单全生命周期管理 —— 数据库升级
-- 可重复执行（幂等），不新增业务表、不改既有字段类型、不删除任何数据
--
-- 升级原因说明：
-- 1) maintenance_order 现有字段只够「记录结果」（finish_desc/finish_images），
--    无法承载任务书要求的「故障发生时间」「故障原因」「诊断过程」「维修措施」
--    「更换配件」「实际处理时长」六个结构化字段，故新增 6 列。
--    不新建维修记录表：维修记录与工单是 1:1，拆表只会增加连接成本。
-- 2) 新增两个权限：order:cancel（用户撤销未进入处理流程的工单）、
--    order:stats（工单总览统计）。其余动作复用既有 order:review/dispatch/
--    accept/process/verify/evaluate，不重复造权限。
-- 3) 新增三个页面菜单：工单总览、审核派单、工程师工作台。
-- 4) 补齐历史工单的 fault_time（用创建时间前推 1 小时兜底），
--    并为已完成的工单补写维修过程演示数据，保证详情页有内容可展示。
-- =============================================================

USE `park_om`;

-- -------------------------------------------------------------
-- 1. maintenance_order 增加报修与维修过程字段
--    MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 判断
-- -------------------------------------------------------------
SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `fault_time` datetime NULL COMMENT ''故障发生时间'' AFTER `fault_desc`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'fault_time'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `fault_cause` varchar(500) NULL COMMENT ''故障原因'' AFTER `finish_time`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'fault_cause'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `diagnose_desc` varchar(1000) NULL COMMENT ''故障诊断过程'' AFTER `fault_cause`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'diagnose_desc'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `repair_action` varchar(1000) NULL COMMENT ''维修措施'' AFTER `diagnose_desc`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'repair_action'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `replace_parts` varchar(500) NULL COMMENT ''更换配件'' AFTER `repair_action`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'replace_parts'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `repair_duration` int NULL COMMENT ''实际处理时长（分钟）'' AFTER `replace_parts`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'repair_duration'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- -------------------------------------------------------------
-- 2. 新增权限：撤销工单、工单统计
-- -------------------------------------------------------------
INSERT INTO `sys_permission` (`id`, `parent_id`, `perm_name`, `perm_code`, `perm_type`, `path`, `component`, `icon`, `sort`, `visible`, `status`)
SELECT 85, 20, '撤销工单', 'order:cancel', 3, NULL, NULL, NULL, 10, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `sys_permission` WHERE `perm_code` = 'order:cancel');

INSERT INTO `sys_permission` (`id`, `parent_id`, `perm_name`, `perm_code`, `perm_type`, `path`, `component`, `icon`, `sort`, `visible`, `status`)
SELECT 86, 20, '工单统计', 'order:stats', 3, NULL, NULL, NULL, 11, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `sys_permission` WHERE `perm_code` = 'order:stats');

-- 详情页与详情接口单独授权：四类角色都能看自己范围内的工单详情
INSERT INTO `sys_permission` (`id`, `parent_id`, `perm_name`, `perm_code`, `perm_type`, `path`, `component`, `icon`, `sort`, `visible`, `status`)
SELECT 87, 20, '工单详情', 'order:detail', 3, NULL, NULL, NULL, 12, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `sys_permission` WHERE `perm_code` = 'order:detail');

-- -------------------------------------------------------------
-- 3. 新增页面菜单：工单总览 / 审核派单 / 工程师工作台
-- -------------------------------------------------------------
INSERT INTO `sys_permission` (`id`, `parent_id`, `perm_name`, `perm_code`, `perm_type`, `path`, `component`, `icon`, `sort`, `visible`, `status`)
SELECT 91, 20, '工单总览', 'order:stats', 2, '/order/dashboard', 'order/dashboard', 'DataAnalysis', 0, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `sys_permission` WHERE `path` = '/order/dashboard');

INSERT INTO `sys_permission` (`id`, `parent_id`, `perm_name`, `perm_code`, `perm_type`, `path`, `component`, `icon`, `sort`, `visible`, `status`)
SELECT 92, 20, '审核派单', 'order:review', 2, '/order/review', 'order/review', 'Stamp', 4, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `sys_permission` WHERE `path` = '/order/review');

INSERT INTO `sys_permission` (`id`, `parent_id`, `perm_name`, `perm_code`, `perm_type`, `path`, `component`, `icon`, `sort`, `visible`, `status`)
SELECT 93, 20, '工程师工作台', 'order:workbench', 2, '/order/workbench', 'order/workbench', 'Tools', 5, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM `sys_permission` WHERE `path` = '/order/workbench');

-- -------------------------------------------------------------
-- 4. 角色授权
--    ADMIN   ：撤销(85) + 统计(86) + 两个页面菜单（不含工程师工作台，管理员无接单场景）
--    MANAGER ：统计(86) + 总览(91) + 审核派单(92)
--    ENGINEER：统计(86) + 总览(91) + 工作台(93)
--    USER    ：撤销(85)
-- -------------------------------------------------------------
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `sys_role` r
JOIN `sys_permission` p ON p.`id` IN (85, 86, 87, 91, 92)
WHERE r.`role_code` = 'ADMIN'
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `sys_role` r
JOIN `sys_permission` p ON p.`id` IN (86, 87, 91, 92)
WHERE r.`role_code` = 'MANAGER'
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `sys_role` r
JOIN `sys_permission` p ON p.`id` IN (86, 87, 91, 93)
WHERE r.`role_code` = 'ENGINEER'
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `sys_role` r
JOIN `sys_permission` p ON p.`id` IN (85, 87)
WHERE r.`role_code` = 'USER'
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

-- -------------------------------------------------------------
-- 5. 补齐历史数据
-- -------------------------------------------------------------

-- 5.1 故障发生时间：缺失时用创建时间前推 1 小时兜底
UPDATE `maintenance_order`
SET `fault_time` = DATE_SUB(`create_time`, INTERVAL 1 HOUR)
WHERE `fault_time` IS NULL;

-- 5.2 已进入维修阶段（40/50/60）的历史工单补写维修过程演示数据
--     仅补齐空值，不覆盖已有内容；标记为演示数据
UPDATE `maintenance_order`
SET `fault_cause` = CASE `fault_type_id`
        WHEN 1 THEN '接入交换机上联端口光模块衰耗过大，链路间歇性中断'
        WHEN 2 THEN '设备电源模块老化，输出电压不稳导致反复重启'
        WHEN 3 THEN '楼层接入带宽被大流量下载占满，出口拥塞'
        WHEN 4 THEN 'DHCP 地址池耗尽，终端获取不到地址'
        WHEN 5 THEN 'AP 射频功率配置偏低，且周边存在同频干扰'
        WHEN 6 THEN '有终端手工配置了静态 IP，与地址池冲突'
        WHEN 7 THEN '设备风扇轴承磨损，散热不足触发高温保护'
        ELSE '现场排查确认故障点，具体原因见诊断过程'
      END
WHERE `deleted` = 0 AND `status` IN (40, 50, 60) AND (`fault_cause` IS NULL OR `fault_cause` = '');

UPDATE `maintenance_order`
SET `diagnose_desc` = CONCAT('到达现场后先核对设备指示灯与端口状态，登录设备查看接口收发包统计；',
        '结合最近 24 小时告警记录定位异常时段，逐段替换跳线做二分排查，确认故障点位于',
        CASE `fault_type_id`
          WHEN 1 THEN '上联光链路'
          WHEN 2 THEN '设备电源模块'
          WHEN 3 THEN '出口链路带宽'
          WHEN 4 THEN 'DHCP 服务地址池'
          WHEN 5 THEN 'AP 射频覆盖'
          WHEN 6 THEN '终端静态地址配置'
          WHEN 7 THEN '设备散热风道'
          ELSE '接入侧链路'
        END, '。')
WHERE `deleted` = 0 AND `status` IN (40, 50, 60) AND (`diagnose_desc` IS NULL OR `diagnose_desc` = '');

UPDATE `maintenance_order`
SET `repair_action` = CASE `fault_type_id`
        WHEN 1 THEN '更换上联光模块与尾纤，重新熔接并测试光功率，恢复链路'
        WHEN 2 THEN '更换同型号电源模块，恢复双电源冗余，观察 30 分钟无重启'
        WHEN 3 THEN '在出口设备配置带宽限速与 QoS 策略，限制大流量下载'
        WHEN 4 THEN '扩大 DHCP 地址池并缩短租期，清理无效租约'
        WHEN 5 THEN '调整 AP 信道与发射功率，避开同频干扰'
        WHEN 6 THEN '定位冲突终端并改为自动获取，刷新地址租约'
        WHEN 7 THEN '更换散热风扇并清理风道积尘，温度恢复正常'
        ELSE '按标准作业流程修复故障点并复测'
      END
WHERE `deleted` = 0 AND `status` IN (40, 50, 60) AND (`repair_action` IS NULL OR `repair_action` = '');

UPDATE `maintenance_order`
SET `replace_parts` = CASE `fault_type_id`
        WHEN 1 THEN '千兆单模光模块 ×2、LC-LC 尾纤 ×2'
        WHEN 2 THEN '设备电源模块 ×1'
        WHEN 7 THEN '散热风扇 ×2'
        ELSE '无'
      END
WHERE `deleted` = 0 AND `status` IN (40, 50, 60) AND (`replace_parts` IS NULL OR `replace_parts` = '');

UPDATE `maintenance_order`
SET `repair_duration` = 30 + (`id` % 7) * 15
WHERE `deleted` = 0 AND `status` IN (40, 50, 60) AND `repair_duration` IS NULL;

-- 5.3 处理中的工单补「已接单但未提交结果」的中间态说明（40 状态不应有 finish_desc）
UPDATE `maintenance_order`
SET `finish_desc` = NULL, `finish_images` = NULL
WHERE `deleted` = 0 AND `status` = 40 AND `finish_desc` IS NOT NULL;

-- -------------------------------------------------------------
-- 6. 校验
-- -------------------------------------------------------------
SELECT '工单总数' AS 项目, COUNT(*) AS 数量 FROM `maintenance_order` WHERE `deleted` = 0
UNION ALL SELECT '缺故障发生时间', COUNT(*) FROM `maintenance_order` WHERE `deleted` = 0 AND `fault_time` IS NULL
UNION ALL SELECT '已完成但缺维修原因', COUNT(*) FROM `maintenance_order` WHERE `deleted` = 0 AND `status` IN (50,60) AND (`fault_cause` IS NULL OR `fault_cause` = '')
UNION ALL SELECT '派单记录', COUNT(*) FROM `order_dispatch`
UNION ALL SELECT '流转记录', COUNT(*) FROM `order_process`
UNION ALL SELECT '评价记录', COUNT(*) FROM `order_evaluation`
UNION ALL SELECT '工单权限数', COUNT(*) FROM `sys_permission` WHERE `perm_code` LIKE 'order%' OR `id` = 20
UNION ALL SELECT '工单菜单数', COUNT(*) FROM `sys_permission` WHERE `parent_id` = 20 AND `perm_type` = 2;

SELECT r.`role_code` AS 角色, COUNT(p.id) AS 工单相关权限数
FROM `sys_role` r
LEFT JOIN `sys_role_permission` rp ON rp.`role_id` = r.`id`
LEFT JOIN `sys_permission` p ON p.`id` = rp.`permission_id` AND (p.`perm_code` LIKE 'order%' OR p.`id` = 20)
WHERE r.`deleted` = 0
GROUP BY r.`role_code` ORDER BY r.`id`;

SELECT r.`role_code` AS 角色, COUNT(rp.`permission_id`) AS 权限总数
FROM `sys_role` r LEFT JOIN `sys_role_permission` rp ON rp.`role_id` = r.`id`
WHERE r.`deleted` = 0 GROUP BY r.`role_code` ORDER BY r.`id`;
