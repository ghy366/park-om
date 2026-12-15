-- =============================================================
-- 智慧园区网络运维工单系统
-- 第六阶段：网络设备告警与实时通知 —— 数据库升级
-- 幂等：可重复执行；不 TRUNCATE、不 DROP、不重建已存在表；保留 24 条历史告警
--
-- 升级原因：
-- 1) device_alarm 已有 24 条历史告警，但只有「一次性结果」字段，缺少
--    首次/最近发生时间、恢复时间、确认人、告警次数、告警来源、规则来源、
--    设备 IP/楼宇快照等，无法支撑「连续异常触发 / 重复合并 / 恢复再触发」。
--    因此只加列，不新建告警主表。
-- 2) 旧 status 语义 0未处理/1处理中/2已处理/3已忽略 与本阶段
--    0未确认/1已确认/2处理中/3已恢复/4已关闭 冲突，必须做一次性数据迁移。
--    迁移条件用「first_time IS NULL」（新列为空 = 尚未迁移的历史行），
--    所以重复执行不会误伤运行时产生的新告警。
-- 3) 新增 4 张表：规则、告警历史、监控指标、通知消息。
-- 4) maintenance_order 加 alarm_id，与 device_alarm.order_id 形成双向关联，
--    并用于「同一告警不能重复创建有效工单」的业务校验。
-- 5) 所有模拟数据带 MOCK 标记（device_metric.source=1、device_alarm.is_mock=1），
--    SNMP 只是预留，不在本阶段接入。
-- =============================================================

USE `park_om`;


-- -------------------------------------------------------------
-- 1. device_alarm 扩展字段（不重建表）
-- -------------------------------------------------------------

-- device_alarm.device_code
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `device_code` varchar(32) NULL COMMENT ''设备编号快照'' AFTER `device_name`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'device_code');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.device_ip
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `device_ip` varchar(50) NULL COMMENT ''设备IP快照'' AFTER `device_code`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'device_ip');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.park_id
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `park_id` bigint NULL DEFAULT 1 COMMENT ''所属园区ID（单园区）'' AFTER `device_ip`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'park_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.building_id
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `building_id` bigint NULL COMMENT ''所属楼宇ID'' AFTER `park_id`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'building_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.building_name
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `building_name` varchar(80) NULL COMMENT ''楼宇名称快照'' AFTER `building_id`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'building_name');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.alarm_source
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `alarm_source` tinyint NOT NULL DEFAULT 2 COMMENT ''来源：1模拟监控 2人工上报 3SNMP采集(预留)'' AFTER `alarm_content`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'alarm_source');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.first_time
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `first_time` datetime NULL COMMENT ''首次发生时间'' AFTER `alarm_time`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'first_time');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.last_time
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `last_time` datetime NULL COMMENT ''最近发生时间'' AFTER `first_time`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'last_time');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.recover_time
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `recover_time` datetime NULL COMMENT ''恢复时间'' AFTER `last_time`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'recover_time');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.confirm_user_id
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `confirm_user_id` bigint NULL COMMENT ''确认人ID'' AFTER `recover_time`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'confirm_user_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.confirm_user_name
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `confirm_user_name` varchar(50) NULL COMMENT ''确认人姓名'' AFTER `confirm_user_id`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'confirm_user_name');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.confirm_time
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `confirm_time` datetime NULL COMMENT ''确认时间'' AFTER `confirm_user_name`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'confirm_time');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.alarm_count
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `alarm_count` int NOT NULL DEFAULT 1 COMMENT ''告警发生次数（合并计数）'' AFTER `confirm_time`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'alarm_count');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.rule_id
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `rule_id` bigint NULL COMMENT ''触发规则ID，人工上报为NULL'' AFTER `alarm_count`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'rule_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.rule_name
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `rule_name` varchar(80) NULL COMMENT ''触发规则名称快照'' AFTER `rule_id`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'rule_name');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.metric_key
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `metric_key` varchar(32) NULL COMMENT ''监控指标：ONLINE/CPU/MEMORY/PACKET_LOSS/LATENCY/TEMPERATURE/INTERFACE'' AFTER `rule_name`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'metric_key');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.metric_value
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `metric_value` decimal(10,2) NULL COMMENT ''触发时指标值'' AFTER `metric_key`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'metric_value');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.metric_unit
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `metric_unit` varchar(20) NULL COMMENT ''指标单位'' AFTER `metric_value`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'metric_unit');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.close_reason
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `close_reason` varchar(500) NULL COMMENT ''关闭原因'' AFTER `handle_remark`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'close_reason');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.is_mock
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `is_mock` tinyint NOT NULL DEFAULT 0 COMMENT ''是否模拟监控产生：1是 0否'' AFTER `close_reason`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'is_mock');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.dedup_key
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `dedup_key` varchar(160) NULL COMMENT ''合并去重键 deviceId:ruleId:round，恢复/关闭后置NULL'' AFTER `is_mock`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'dedup_key');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- device_alarm.last_metric_json
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD COLUMN `last_metric_json` varchar(1000) NULL COMMENT ''最近一次 MOCK/SNMP 指标快照JSON'' AFTER `dedup_key`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND column_name = 'last_metric_json');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- maintenance_order：告警转工单反向关联

-- maintenance_order.alarm_id
SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `maintenance_order` ADD COLUMN `alarm_id` bigint NULL COMMENT ''来源告警ID，NULL表示用户报修'' AFTER `device_id`',
  'SELECT 1') FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND column_name = 'alarm_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- -------------------------------------------------------------
-- 2. 索引（信息_schema 判重，幂等）
--    uk_dedup_key 是并发不产生重复告警的数据库兜底：
--    同一设备+规则+轮次只能有一条未恢复告警；恢复/关闭后 dedup_key 置 NULL。
-- -------------------------------------------------------------

SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD UNIQUE KEY `uk_dedup_key` (`dedup_key`)',
  'SELECT 1') FROM information_schema.statistics
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND index_name = 'uk_dedup_key');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD KEY `idx_first_time` (`first_time`)',
  'SELECT 1') FROM information_schema.statistics
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND index_name = 'idx_first_time');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD KEY `idx_device_status` (`device_id`,`status`)',
  'SELECT 1') FROM information_schema.statistics
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND index_name = 'idx_device_status');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `device_alarm` ADD KEY `idx_rule_id` (`rule_id`)',
  'SELECT 1') FROM information_schema.statistics
  WHERE table_schema = 'park_om' AND table_name = 'device_alarm' AND index_name = 'idx_rule_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE `maintenance_order` ADD KEY `idx_alarm_id` (`alarm_id`)',
  'SELECT 1') FROM information_schema.statistics
  WHERE table_schema = 'park_om' AND table_name = 'maintenance_order' AND index_name = 'idx_alarm_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- -------------------------------------------------------------
-- 3. 新增 4 张表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `alarm_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `rule_code` varchar(64) NOT NULL COMMENT '规则编码（唯一）',
  `rule_name` varchar(80) NOT NULL COMMENT '规则名称',
  `monitor_scope` tinyint NOT NULL DEFAULT 1 COMMENT '监控对象：1全部设备 2指定设备 3指定楼宇',
  `scope_ids` varchar(500) NULL COMMENT '监控对象ID列表，逗号分隔',
  `alarm_type` tinyint NOT NULL COMMENT '告警类型 1~9',
  `alarm_level` tinyint NOT NULL DEFAULT 3 COMMENT '告警等级 1~4',
  `metric_key` varchar(32) NOT NULL COMMENT 'ONLINE/CPU/MEMORY/PACKET_LOSS/LATENCY/TEMPERATURE/INTERFACE',
  `threshold_value` decimal(10,2) NOT NULL COMMENT '阈值',
  `threshold_op` varchar(8) NOT NULL DEFAULT '>=' COMMENT '比较符：>= / <= / =',
  `duration_count` int NOT NULL DEFAULT 3 COMMENT '连续异常次数达到该值才触发',
  `recover_count` int NOT NULL DEFAULT 2 COMMENT '连续正常次数达到该值才恢复',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用：1是 0否',
  `rule_desc` varchar(500) NULL COMMENT '告警说明',
  `create_by` varchar(50) NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rule_code` (`rule_code`),
  KEY `idx_enabled` (`enabled`,`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='告警规则表';

CREATE TABLE IF NOT EXISTS `alarm_history` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `alarm_id` bigint NOT NULL COMMENT '告警ID',
  `action_type` tinyint NOT NULL COMMENT '1触发 2重复合并 3确认 4恢复 5关闭 6转工单 7人工上报 8规则停用',
  `old_status` tinyint NULL COMMENT '变更前状态',
  `new_status` tinyint NULL COMMENT '变更后状态',
  `operator_id` bigint NULL COMMENT '操作人ID，系统为NULL',
  `operator_name` varchar(50) NULL COMMENT '操作人姓名/系统',
  `content` varchar(1000) NULL COMMENT '说明（含 MOCK 指标快照）',
  `is_mock` tinyint NOT NULL DEFAULT 0 COMMENT '是否模拟监控动作',
  `biz_key` varchar(120) NULL COMMENT '幂等业务键，防重复写入',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_hist_biz` (`biz_key`),
  KEY `idx_hist_alarm` (`alarm_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='告警处理时间轴';

CREATE TABLE IF NOT EXISTS `device_metric` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `device_id` bigint NOT NULL COMMENT '设备ID',
  `device_code` varchar(32) NULL COMMENT '设备编号快照',
  `online_status` tinyint NOT NULL DEFAULT 1 COMMENT '在线状态：1在线 0离线',
  `cpu_usage` decimal(5,2) NULL COMMENT 'CPU使用率%',
  `memory_usage` decimal(5,2) NULL COMMENT '内存使用率%',
  `latency_ms` decimal(10,2) NULL COMMENT '网络延迟ms',
  `packet_loss` decimal(5,2) NULL COMMENT '丢包率%',
  `temperature` decimal(5,2) NULL COMMENT '温度℃',
  `interface_status` tinyint NOT NULL DEFAULT 1 COMMENT '接口状态：1正常 0异常',
  `source` tinyint NOT NULL DEFAULT 1 COMMENT '采集来源：1MOCK模拟 2SNMP真实(预留)',
  `collect_batch` varchar(40) NULL COMMENT '采集批次号',
  `collect_time` datetime NOT NULL COMMENT '采集时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_metric_device_time` (`device_id`,`collect_time`),
  KEY `idx_metric_batch` (`collect_batch`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备监控指标记录（MOCK 明确标识）';

CREATE TABLE IF NOT EXISTS `notification_message` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '接收用户ID',
  `notify_type` varchar(32) NOT NULL COMMENT 'NEW_ALARM/URGENT_ALARM/ALARM_RECOVER/ORDER_CREATED/ORDER_STATUS/ORDER_VERIFY/SYSTEM',
  `title` varchar(120) NOT NULL COMMENT '消息标题',
  `content` varchar(500) NULL COMMENT '消息内容',
  `alarm_id` bigint NULL COMMENT '关联告警ID',
  `order_id` bigint NULL COMMENT '关联工单ID',
  `is_read` tinyint NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
  `read_time` datetime NULL COMMENT '阅读时间',
  `is_mock` tinyint NOT NULL DEFAULT 0 COMMENT '是否由 MOCK 告警触发',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_notify_user_read` (`user_id`,`is_read`,`deleted`),
  KEY `idx_notify_user_time` (`user_id`,`create_time`),
  KEY `idx_notify_type` (`notify_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知消息（可靠存储源，WebSocket 仅实时提醒）';

-- -------------------------------------------------------------
-- 4. 历史 24 条告警一次性迁移（first_time IS NULL 是幂等条件）
-- -------------------------------------------------------------
-- 4.1 状态与类型语义映射（必须用单条 CASE 更新，避免链式 UPDATE 二次命中）
--     旧 status：0未处理 1处理中 2已处理 3已忽略
--     新 status：0未确认 1已确认 2处理中 3已恢复 4已关闭
UPDATE `device_alarm`
SET `status` = CASE `status` WHEN 1 THEN 2 WHEN 2 THEN 4 WHEN 3 THEN 4 ELSE `status` END
WHERE `first_time` IS NULL;
--     旧 type：1离线 2CPU 3端口 4网络中断 5流量 6硬件故障
--     新 type：1离线 2CPU 3内存 4接口异常 5丢包 6延迟 7温度 8电源 9设备故障
UPDATE `device_alarm`
SET `alarm_type` = CASE `alarm_type` WHEN 3 THEN 4 WHEN 4 THEN 1 WHEN 6 THEN 9 ELSE `alarm_type` END
WHERE `first_time` IS NULL;

-- 4.2 补齐新字段（设备/楼宇快照取自现有档案，不编造采集数据）
UPDATE `device_alarm` a
  LEFT JOIN `network_device` d ON d.id = a.device_id
  LEFT JOIN `park_building` b ON b.id = d.building_id
SET a.device_code = d.device_code,
    a.device_ip = d.ip_address,
    a.building_id = d.building_id,
    a.building_name = b.building_name,
    a.park_id = 1,
    a.alarm_source = 2,
    a.first_time = a.alarm_time,
    a.last_time = a.alarm_time,
    a.alarm_count = 1,
    a.is_mock = 0,
    a.confirm_user_id = CASE WHEN a.handler_id IS NOT NULL THEN a.handler_id ELSE NULL END,
    a.confirm_user_name = CASE WHEN a.handler_id IS NOT NULL THEN a.handler_name ELSE NULL END,
    a.confirm_time = CASE WHEN a.handler_id IS NOT NULL THEN a.handle_time ELSE NULL END,
    a.close_reason = CASE WHEN a.status = 4 THEN a.handle_remark ELSE NULL END,
    a.recover_time = CASE WHEN a.status = 3 THEN a.handle_time ELSE NULL END
WHERE a.first_time IS NULL;

-- 4.3 为历史告警补时间轴（biz_key 唯一，重复执行不新增）
INSERT IGNORE INTO `alarm_history`
  (`alarm_id`,`action_type`,`old_status`,`new_status`,`operator_id`,`operator_name`,`content`,`is_mock`,`biz_key`,`create_time`)
SELECT a.id, 7, NULL, a.status, NULL, '历史数据',
       CONCAT('第二阶段初始化告警记录（非 MOCK 采集）：', a.alarm_title), 0,
       CONCAT('MIGRATE-', a.id, '-INIT'), a.alarm_time
FROM `device_alarm` a WHERE a.id <= 24;

-- 4.4 列注释更新为新枚举（重复执行无副作用，不改动数据）
ALTER TABLE `device_alarm` MODIFY COLUMN `alarm_type` tinyint NOT NULL DEFAULT 1
  COMMENT '类型：1设备离线 2CPU过高 3内存过高 4接口异常 5丢包过高 6延迟过高 7温度过高 8电源异常 9设备故障';
ALTER TABLE `device_alarm` MODIFY COLUMN `alarm_level` tinyint NOT NULL DEFAULT 3
  COMMENT '等级：1紧急 2严重 3警告 4提示';
ALTER TABLE `device_alarm` MODIFY COLUMN `status` tinyint NOT NULL DEFAULT 0
  COMMENT '状态：0未确认 1已确认 2处理中 3已恢复 4已关闭';

-- -------------------------------------------------------------
-- 5. 权限、菜单与角色授权（显式 ID 101~111，ON DUPLICATE 幂等）
--    复用已有 alarm:list(id 12) / alarm:handle(id 63)，不重复创建。
-- -------------------------------------------------------------
INSERT INTO `sys_permission`
  (`id`,`parent_id`,`perm_name`,`perm_code`,`perm_type`,`path`,`component`,`icon`,`sort`,`visible`,`status`)
VALUES
  (101,10,'告警总览','alarm:stats',2,'/alarm/overview','alarm/overview','DataAnalysis',1,1,1),
  (102,10,'告警规则','alarm:rule:list',2,'/alarm/rules','alarm/rules','Setting',3,1,1),
  (103,10,'消息中心','notification:list',2,'/notification/center','notification/index','Message',4,1,1),
  (104,12,'告警详情','alarm:detail',3,NULL,NULL,NULL,1,1,1),
  (105,12,'告警确认','alarm:confirm',3,NULL,NULL,NULL,2,1,1),
  (106,12,'告警关闭','alarm:close',3,NULL,NULL,NULL,3,1,1),
  (107,12,'人工上报告警','alarm:manual',3,NULL,NULL,NULL,4,1,1),
  (108,12,'告警转工单','alarm:order',3,NULL,NULL,NULL,5,1,1),
  (109,102,'规则编辑','alarm:rule:edit',3,NULL,NULL,NULL,1,1,1),
  (110,101,'模拟监控测试','alarm:test',3,NULL,NULL,NULL,1,1,1),
  (111,103,'消息标记已读','notification:read',3,NULL,NULL,NULL,1,1,1)
ON DUPLICATE KEY UPDATE `perm_name`=VALUES(`perm_name`), `perm_code`=VALUES(`perm_code`),
  `path`=VALUES(`path`), `component`=VALUES(`component`), `status`=1;

-- 确保 /alarm/list 旧菜单指向本阶段实现的告警列表组件
UPDATE `sys_permission` SET `component`='alarm/index', `path`='/alarm/list' WHERE `id`=12;

-- ADMIN：全部
INSERT IGNORE INTO `sys_role_permission` (`role_id`,`permission_id`)
SELECT 1, `id` FROM `sys_permission` WHERE `id` BETWEEN 101 AND 111;
-- MANAGER：查看/确认/关闭/人工上报/转工单/消息，不给规则编辑与模拟监控测试
INSERT IGNORE INTO `sys_role_permission` (`role_id`,`permission_id`)
SELECT 2, `id` FROM `sys_permission` WHERE `id` IN (101,102,103,104,105,106,107,108,111);
-- ENGINEER：只读 + 消息（数据范围由 AlarmScopeService 限制）
INSERT IGNORE INTO `sys_role_permission` (`role_id`,`permission_id`)
SELECT 3, `id` FROM `sys_permission` WHERE `id` IN (101,103,104,111);
-- USER：只有自己的消息，无任何告警管理权限
INSERT IGNORE INTO `sys_role_permission` (`role_id`,`permission_id`)
SELECT 4, `id` FROM `sys_permission` WHERE `id` IN (103,111);

-- -------------------------------------------------------------
-- 6. 系统配置（MOCK 开关与 SNMP 预留开关，明确未接入真实设备）
-- -------------------------------------------------------------
INSERT IGNORE INTO `sys_config` (`config_key`,`config_name`,`config_value`,`config_type`,`remark`) VALUES
 ('alarm.mock.enabled','模拟监控引擎开关','true','boolean','仅生成 MOCK 指标，不代表真实 SNMP 采集'),
 ('alarm.mock.interval.seconds','模拟监控周期（秒）','60','number','定时任务执行间隔'),
 ('alarm.mock.anomaly.ratio','模拟异常设备比例','0.15','number','大部分设备正常，少量持续异常'),
 ('alarm.rule.merge.enabled','告警合并开关','true','boolean','同设备同规则未恢复告警合并计数'),
 ('alarm.notify.enabled','告警实时通知','true','boolean','第二阶段已有，此处仅确保值存在'),
 ('alarm.snmp.enabled','真实SNMP采集','false','boolean','预留扩展：本阶段未接入真实设备'),
 ('alarm.websocket.enabled','WebSocket推送开关','true','boolean','关闭后仍持久化消息，仅不实时推送');
UPDATE `sys_config` SET `config_value`='true', `remark`='仅生成 MOCK 指标，不代表真实 SNMP 采集'
 WHERE `config_key`='alarm.mock.enabled';

-- -------------------------------------------------------------
-- 7. 6 条默认规则（rule_code 唯一，重复执行不覆盖人工修改）
-- -------------------------------------------------------------
INSERT IGNORE INTO `alarm_rule`
 (`rule_code`,`rule_name`,`monitor_scope`,`alarm_type`,`alarm_level`,`metric_key`,`threshold_value`,`threshold_op`,`duration_count`,`recover_count`,`enabled`,`rule_desc`,`create_by`)
VALUES
 ('RULE_OFFLINE','设备离线检测',1,1,1,'ONLINE',0,'=',3,2,1,'连续 3 次检测到离线才触发，连续 2 次在线自动恢复','系统初始化'),
 ('RULE_CPU','CPU 使用率过高',1,2,2,'CPU',85,'>=',3,2,1,'CPU 持续高于 85% 触发严重告警','系统初始化'),
 ('RULE_MEMORY','内存使用率过高',1,3,3,'MEMORY',90,'>=',3,2,1,'内存持续高于 90% 触发警告告警','系统初始化'),
 ('RULE_PACKET_LOSS','网络丢包率过高',1,5,2,'PACKET_LOSS',10,'>=',3,2,1,'丢包率持续高于 10% 触发严重告警','系统初始化'),
 ('RULE_LATENCY','网络延迟过高',1,6,3,'LATENCY',200,'>=',3,2,1,'延迟持续高于 200ms 触发警告告警','系统初始化'),
 ('RULE_TEMPERATURE','设备温度过高',1,7,2,'TEMPERATURE',65,'>=',3,2,1,'温度持续高于 65℃ 触发严重告警','系统初始化');

-- -------------------------------------------------------------
-- 8. 升级后校验（人工复核用）
-- -------------------------------------------------------------
SELECT 'device_alarm' tbl, COUNT(*) rows_total FROM device_alarm
UNION ALL SELECT 'alarm_history', COUNT(*) FROM alarm_history
UNION ALL SELECT 'alarm_rule', COUNT(*) FROM alarm_rule
UNION ALL SELECT 'device_metric', COUNT(*) FROM device_metric
UNION ALL SELECT 'notification_message', COUNT(*) FROM notification_message
UNION ALL SELECT 'maintenance_order', COUNT(*) FROM maintenance_order;
SELECT `status`, COUNT(*) c FROM `device_alarm` GROUP BY `status` ORDER BY `status`;
