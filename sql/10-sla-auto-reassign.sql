-- =============================================================
-- 智慧园区网络运维工单系统
-- 第十阶段：SLA 时限管理与逾期自动改派 —— 数据库升级
-- 可重复执行（幂等），不删除任何数据
--
-- 升级原因说明：
-- 1) 原工单只有 expect_time 一个期限，且只有派单时才会写入，
--    待派单/待接单阶段没有「响应时限」，无法按优先级做 SLA 管理。
--    新增 respond_deadline（响应期限）与 SLA 通知阶段、改派次数等字段。
-- 2) SLA 规则、预警提前量、自动改派开关/阈值都放在 sys_config，
--    管理员可在「工单总览 - SLA 配置」中在线修改，无需重启。
-- 3) 回填历史工单的期限，保证升级后立即有可统计的 SLA 数据。
-- =============================================================

USE `park_om`;

-- -------------------------------------------------------------
-- 1. maintenance_order 增加 SLA 字段
--    MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 判断
-- -------------------------------------------------------------
SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `respond_deadline` datetime NULL COMMENT ''响应期限（派单后应接单时间）'' AFTER `expect_time`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'respond_deadline'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `sla_notify_stage` tinyint NOT NULL DEFAULT 0 COMMENT ''SLA 通知阶段：0未通知 1预警 2刚逾期 3逾期30分钟 4逾期2小时'' AFTER `respond_deadline`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'sla_notify_stage'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `reassign_count` int NOT NULL DEFAULT 0 COMMENT ''自动改派次数'' AFTER `sla_notify_stage`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'reassign_count'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD COLUMN `last_reassign_time` datetime NULL COMMENT ''最后一次自动改派时间'' AFTER `reassign_count`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'last_reassign_time'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 扫描任务按「状态 + 期限」查询，补一个联合索引
SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `maintenance_order` ADD INDEX `idx_status_expect` (`status`, `expect_time`)',
    'SELECT 1')
  FROM information_schema.statistics
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND index_name = 'idx_status_expect'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- -------------------------------------------------------------
-- 2. SLA 与自动改派配置
--    order.sla.config 为 JSON 数组，按优先级 1紧急 / 2高 / 3普通 / 4低
--    分别配置 respondMinutes（响应时限，分钟）与 resolveHours（处理时限，小时）
-- -------------------------------------------------------------
INSERT IGNORE INTO `sys_config` (`config_key`, `config_name`, `config_value`, `config_type`, `remark`) VALUES
('order.sla.enabled',           'SLA 时限管理开关',   'true', 'boolean', '按优先级计算响应/处理期限，关闭后不再预警与自动改派'),
('order.sla.config',            'SLA 时限规则',       '[{"priority":1,"respondMinutes":15,"resolveHours":2},{"priority":2,"respondMinutes":30,"resolveHours":4},{"priority":3,"respondMinutes":60,"resolveHours":8},{"priority":4,"respondMinutes":120,"resolveHours":24}]', 'json', '按优先级配置响应时限（分钟）与处理时限（小时）'),
('order.sla.warn.minutes',      'SLA 预警提前量',     '10',  'number',  '距期限不足该分钟数时推送即将逾期预警'),
('order.sla.notify.enabled',    'SLA 分级超时通知',   'true', 'boolean', '按 预警 / 刚逾期 / 逾期30分钟 / 逾期2小时 分级通知并逐级升级'),
('order.auto.reassign.enabled', '逾期自动改派开关',   'true', 'boolean', '超过阈值仍未接单或未处理时自动改派给其他工程师'),
('order.auto.reassign.minutes', '自动改派阈值',       '30',   'number',  '逾期超过该分钟数触发自动改派'),
('order.auto.reassign.max',     '单工单最大改派次数', '2',    'number',  '达到上限后只通知不建单，避免工单反复流转');

-- -------------------------------------------------------------
-- 3. 回填历史工单：缺失期限的按创建时间 + 普通优先级时限兜底
-- -------------------------------------------------------------
UPDATE `maintenance_order`
SET `expect_time` = DATE_ADD(`create_time`, INTERVAL 8 HOUR)
WHERE `deleted` = 0 AND `expect_time` IS NULL AND `status` IN (20, 30, 40, 50);

UPDATE `maintenance_order`
SET `respond_deadline` = DATE_ADD(`dispatch_time`, INTERVAL 60 MINUTE)
WHERE `deleted` = 0 AND `status` = 30 AND `respond_deadline` IS NULL AND `dispatch_time` IS NOT NULL;

-- -------------------------------------------------------------
-- 4. 校验
-- -------------------------------------------------------------
SELECT 'SLA 配置项' AS 项目, COUNT(*) AS 数量 FROM `sys_config` WHERE `config_key` LIKE 'order.sla%' OR `config_key` LIKE 'order.auto.reassign%'
UNION ALL SELECT '待接单缺响应期限', COUNT(*) FROM `maintenance_order` WHERE `deleted` = 0 AND `status` = 30 AND `respond_deadline` IS NULL
UNION ALL SELECT '在办工单缺处理期限', COUNT(*) FROM `maintenance_order` WHERE `deleted` = 0 AND `status` IN (20,40,50) AND `expect_time` IS NULL
UNION ALL SELECT '已自动改派工单', COUNT(*) FROM `maintenance_order` WHERE `deleted` = 0 AND `reassign_count` > 0;
