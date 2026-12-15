-- =============================================================
-- 智慧园区网络运维工单系统
-- 第四阶段：园区资源与网络设备管理 —— 数据库升级
-- 可重复执行（幂等）
--
-- 升级原因说明：
-- 1) 「园区基本信息」需要一个载体。sys_config 是键值配置表，不适合存放
--    结构化园区档案（名称/地址/面积/负责人），因此新增单行表 park_info。
-- 2) park_room 缺少「机房负责人」「机房位置」，前端表单无法落地，新增字段。
-- 3) 「设备状态历史」在现有 20 张表中无载体，新增 device_status_log。
-- 4) 第四阶段新增园区/楼层/机房/设备详情/设备状态 权限标识。
-- 5) 补齐演示数据：楼栋机房、设备所属机房、状态变更历史。
-- 不新增其它业务表，不修改既有字段类型。
-- =============================================================

USE `park_om`;

-- -------------------------------------------------------------
-- 1. 园区基本信息表（单行档案）
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `park_info` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `park_code` varchar(32) NOT NULL COMMENT '园区编号',
  `park_name` varchar(80) NOT NULL COMMENT '园区名称',
  `address` varchar(200) DEFAULT NULL COMMENT '园区地址',
  `area` decimal(10,2) DEFAULT NULL COMMENT '占地面积（㎡）',
  `manager_name` varchar(50) DEFAULT NULL COMMENT '园区负责人',
  `manager_phone` varchar(20) DEFAULT NULL COMMENT '负责人电话',
  `description` varchar(1000) DEFAULT NULL COMMENT '园区简介',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_park_code` (`park_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='园区基本信息表';

INSERT INTO `park_info` (`id`, `park_code`, `park_name`, `address`, `area`, `manager_name`, `manager_phone`, `description`)
SELECT 1, 'PARK-001', '智慧园区', '高新区创新大道 88 号', 126000.00, '陈建国', '13900000100',
       '智慧园区聚焦云计算、物联网与智能制造产业，建成研发、办公、综合服务三大功能片区，园区网络采用核心—汇聚—接入三层架构，出口双防火墙冗余。'
WHERE NOT EXISTS (SELECT 1 FROM `park_info` WHERE `id` = 1);

-- -------------------------------------------------------------
-- 2. park_room 增加「机房位置 / 负责人 / 负责人电话」
--    MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 判断
-- -------------------------------------------------------------
SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `park_room` ADD COLUMN `location` varchar(120) NULL COMMENT ''机房位置'' AFTER `room_type`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'park_room' AND column_name = 'location'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `park_room` ADD COLUMN `manager_name` varchar(50) NULL COMMENT ''机房负责人'' AFTER `location`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'park_room' AND column_name = 'manager_name'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `park_room` ADD COLUMN `manager_phone` varchar(20) NULL COMMENT ''负责人电话'' AFTER `manager_name`',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = 'park_om' AND table_name = 'park_room' AND column_name = 'manager_phone'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- -------------------------------------------------------------
-- 3. 设备状态变更历史表
--    设备状态修改（含故障、维修、恢复）必须留痕，支撑「设备详情-运行状态」
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `device_status_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `device_id` bigint NOT NULL COMMENT '设备ID',
  `device_code` varchar(32) NOT NULL COMMENT '设备编号快照',
  `old_status` tinyint DEFAULT NULL COMMENT '变更前状态：0离线 1在线 2故障 3维护中',
  `new_status` tinyint NOT NULL COMMENT '变更后状态',
  `change_reason` varchar(200) DEFAULT NULL COMMENT '变更原因',
  `source` tinyint NOT NULL DEFAULT 1 COMMENT '来源：1人工变更 2告警联动 3系统检测',
  `operator_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `operator_name` varchar(50) DEFAULT NULL COMMENT '操作人姓名',
  `change_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变更时间',
  PRIMARY KEY (`id`),
  KEY `idx_device_time` (`device_id`, `change_time`),
  KEY `idx_change_time` (`change_time`),
  CONSTRAINT `fk_status_log_device` FOREIGN KEY (`device_id`) REFERENCES `network_device` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='设备状态变更历史';

-- -------------------------------------------------------------
-- 4. 权限标识
--    4.1 园区资源菜单改为资源总览页（树形结构 + 详情面板）
--    4.2 补齐楼宇/楼层/机房按钮权限
--    4.3 补齐设备详情/设备状态权限
-- -------------------------------------------------------------
UPDATE `sys_permission`
SET `perm_name` = '资源总览', `path` = '/park/resource', `component` = 'park/resource', `icon` = 'OfficeBuilding', `sort` = 1
WHERE `id` = 31;

INSERT INTO `sys_permission` (`id`, `parent_id`, `perm_name`, `perm_code`, `perm_type`, `path`, `component`, `icon`, `sort`, `visible`, `status`)
VALUES
(71, 31, '园区信息编辑', 'park:info:edit',       3, NULL, NULL, NULL, 1,  1, 1),
(72, 31, '楼宇新增',     'park:building:add',    3, NULL, NULL, NULL, 2,  1, 1),
(73, 31, '楼宇编辑',     'park:building:edit',   3, NULL, NULL, NULL, 3,  1, 1),
(74, 31, '楼宇删除',     'park:building:delete', 3, NULL, NULL, NULL, 4,  1, 1),
(75, 31, '楼层查询',     'park:floor:list',      3, NULL, NULL, NULL, 5,  1, 1),
(76, 31, '楼层新增',     'park:floor:add',       3, NULL, NULL, NULL, 6,  1, 1),
(77, 31, '楼层编辑',     'park:floor:edit',      3, NULL, NULL, NULL, 7,  1, 1),
(78, 31, '楼层删除',     'park:floor:delete',    3, NULL, NULL, NULL, 8,  1, 1),
(79, 31, '机房查询',     'park:room:list',       3, NULL, NULL, NULL, 9,  1, 1),
(80, 31, '机房新增',     'park:room:add',        3, NULL, NULL, NULL, 10, 1, 1),
(81, 31, '机房编辑',     'park:room:edit',       3, NULL, NULL, NULL, 11, 1, 1),
(82, 31, '机房删除',     'park:room:delete',     3, NULL, NULL, NULL, 12, 1, 1),
(83, 11, '设备详情',     'park:device:detail',   3, NULL, NULL, NULL, 4,  1, 1),
(84, 11, '设备状态变更', 'park:device:status',   3, NULL, NULL, NULL, 5,  1, 1)
ON DUPLICATE KEY UPDATE
  `parent_id` = VALUES(`parent_id`),
  `perm_name` = VALUES(`perm_name`),
  `perm_code` = VALUES(`perm_code`),
  `sort`      = VALUES(`sort`);

-- 4.4 超级管理员拥有全部权限（含本阶段新增）
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 1, p.`id` FROM `sys_permission` p
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = 1 AND rp.`permission_id` = p.`id`
);

-- 4.5 园区管理员：园区资源全套 + 设备详情/状态（设备增删改已在第二阶段授予）
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id` FROM `sys_role` r
JOIN `sys_permission` p ON p.`perm_code` IN (
  'park:info:edit',
  'park:building:add', 'park:building:edit', 'park:building:delete',
  'park:floor:list', 'park:floor:add', 'park:floor:edit', 'park:floor:delete',
  'park:room:list', 'park:room:add', 'park:room:edit', 'park:room:delete',
  'park:device:detail', 'park:device:status'
)
WHERE r.`role_code` = 'MANAGER' AND r.`deleted` = 0
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

-- 4.6 运维工程师：可查看设备详情（处理故障需要），但不能改设备档案
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id` FROM `sys_role` r
JOIN `sys_permission` p ON p.`perm_code` = 'park:device:detail'
WHERE r.`role_code` = 'ENGINEER' AND r.`deleted` = 0
  AND NOT EXISTS (SELECT 1 FROM `sys_role_permission` rp WHERE rp.`role_id` = r.`id` AND rp.`permission_id` = p.`id`);

-- -------------------------------------------------------------
-- 5. 演示数据补全
--    5.1 补齐楼层机房（每层接入设备都有归属机房）
--    5.2 机房位置与负责人
--    5.3 设备归位到机房
-- -------------------------------------------------------------
INSERT INTO `park_room` (`building_id`, `floor_id`, `room_code`, `room_name`, `room_type`, `location`, `manager_name`, `manager_phone`, `area`, `temperature`, `humidity`, `status`, `remark`)
VALUES
(1, 4,  'A-F4-01', 'A栋4层机房',      '楼层机房', 'A栋4层 401 室东侧',  '张伟', '13800000011', 32.00, 23.5, 48.0, 1, '4层实验区接入设备汇聚点'),
(1, 5,  'A-F5-01', 'A栋5层机房',      '楼层机房', 'A栋5层 501 室东侧',  '张伟', '13800000011', 28.00, 24.0, 47.0, 1, '5层办公区接入设备汇聚点'),
(1, 6,  'A-F6-01', 'A栋6层弱电间',    '弱电间',   'A栋6层 走廊东端',    '张伟', '13800000011', 12.00, 24.5, 50.0, 1, '6层会议区弱电接入'),
(2, 9,  'B-F3-01', 'B栋3层机房',      '楼层机房', 'B栋3层 302 室北侧',  '李强', '13800000012', 26.00, 23.0, 46.0, 1, '3层办公区接入设备汇聚点'),
(2, 10, 'B-F4-01', 'B栋4层机房',      '楼层机房', 'B栋4层 402 室北侧',  '李强', '13800000012', 26.00, 23.2, 47.5, 1, '4层办公区接入设备汇聚点'),
(3, 13, 'C-F2-01', 'C栋2层配线间',    '配线间',   'C栋2层 会议区西侧',  '王芳', '13800000013', 15.00, 24.0, 49.0, 1, '2层会议区配线'),
(3, 14, 'C-F3-01', 'C栋3层托管机房',  '核心机房', 'C栋3层 301 室',      '王芳', '13800000013', 86.00, 21.5, 45.0, 1, '托管服务器专区，双路市电 + UPS')
ON DUPLICATE KEY UPDATE
  `room_name` = VALUES(`room_name`),
  `location`  = VALUES(`location`),
  `manager_name` = VALUES(`manager_name`),
  `manager_phone` = VALUES(`manager_phone`);

-- 既有 6 间机房补位置与负责人
UPDATE `park_room` SET `location` = 'A栋1层 101 室',      `manager_name` = '张伟', `manager_phone` = '13800000011' WHERE `room_code` = 'A-CORE-01';
UPDATE `park_room` SET `location` = 'A栋2层 201 室东侧',  `manager_name` = '张伟', `manager_phone` = '13800000011' WHERE `room_code` = 'A-F2-01';
UPDATE `park_room` SET `location` = 'A栋3层 301 室东侧',  `manager_name` = '张伟', `manager_phone` = '13800000011' WHERE `room_code` = 'A-F3-01';
UPDATE `park_room` SET `location` = 'B栋1层 101 室北侧',  `manager_name` = '李强', `manager_phone` = '13800000012' WHERE `room_code` = 'B-F1-01';
UPDATE `park_room` SET `location` = 'B栋2层 202 室弱电井', `manager_name` = '李强', `manager_phone` = '13800000012' WHERE `room_code` = 'B-F2-01';
UPDATE `park_room` SET `location` = 'C栋1层 大厅弱电井',  `manager_name` = '王芳', `manager_phone` = '13800000013' WHERE `room_code` = 'C-F1-01';

-- 设备归位：按楼层匹配同层机房，保证「楼宇-楼层-机房-设备」链路完整
UPDATE `network_device` d
JOIN `park_room` r ON r.`floor_id` = d.`floor_id` AND r.`deleted` = 0
SET d.`room_id` = r.`id`
WHERE d.`room_id` IS NULL AND d.`deleted` = 0;

-- -------------------------------------------------------------
-- 6. 设备状态历史演示数据（模拟监控数据，非真实设备采集）
--    6.1 每台设备补一条纳管基线
--    6.2 非在线设备补变更记录
-- -------------------------------------------------------------
-- 基线时间取设备建档时间，保证状态历史不早于设备存在时间
INSERT INTO `device_status_log` (`device_id`, `device_code`, `old_status`, `new_status`, `change_reason`, `source`, `operator_id`, `operator_name`, `change_time`)
SELECT d.`id`, d.`device_code`, NULL, 1, '设备纳管建档，初始状态在线', 1, 1, '系统管理员',
       IFNULL(d.`create_time`, NOW())
FROM `network_device` d
WHERE d.`deleted` = 0
  AND NOT EXISTS (SELECT 1 FROM `device_status_log` l WHERE l.`device_id` = d.`id`);

INSERT INTO `device_status_log` (`device_id`, `device_code`, `old_status`, `new_status`, `change_reason`, `source`, `operator_id`, `operator_name`, `change_time`)
SELECT d.`id`, d.`device_code`, 1, d.`status`,
       CASE d.`status`
         WHEN 0 THEN '巡检发现设备失联，端口无光'
         WHEN 2 THEN '端口 CRC 错包激增，判定硬件故障'
         WHEN 3 THEN '上联链路割接，进入计划维护窗口'
         ELSE '状态复核，设备运行正常'
       END,
       CASE WHEN d.`status` = 2 THEN 2 ELSE 1 END,
       4, '刘伟',
       LEAST(NOW(), DATE_ADD(IFNULL(d.`create_time`, NOW()), INTERVAL (1 + d.`id` % 12) HOUR))
FROM `network_device` d
WHERE d.`deleted` = 0 AND d.`status` <> 1
  AND NOT EXISTS (
    SELECT 1 FROM `device_status_log` l WHERE l.`device_id` = d.`id` AND l.`old_status` IS NOT NULL
  );

-- 6.3 修正存量历史记录：任何状态变更都不得早于设备建档时间
UPDATE `device_status_log` l
JOIN `network_device` d ON d.`id` = l.`device_id`
SET l.`change_time` = d.`create_time`
WHERE l.`old_status` IS NULL AND l.`change_time` < d.`create_time`;

UPDATE `device_status_log` l
JOIN `network_device` d ON d.`id` = l.`device_id`
SET l.`change_time` = LEAST(NOW(), DATE_ADD(d.`create_time`, INTERVAL 30 MINUTE))
WHERE l.`old_status` IS NOT NULL AND l.`change_time` <= d.`create_time`;

-- -------------------------------------------------------------
-- 7. 校验
-- -------------------------------------------------------------
SELECT '楼宇' AS 资源, COUNT(*) AS 数量 FROM `park_building` WHERE `deleted` = 0
UNION ALL SELECT '楼层', COUNT(*) FROM `park_floor` WHERE `deleted` = 0
UNION ALL SELECT '机房', COUNT(*) FROM `park_room` WHERE `deleted` = 0
UNION ALL SELECT '设备', COUNT(*) FROM `network_device` WHERE `deleted` = 0
UNION ALL SELECT '设备未归机房', COUNT(*) FROM `network_device` WHERE `deleted` = 0 AND `room_id` IS NULL
UNION ALL SELECT '状态历史', COUNT(*) FROM `device_status_log`;

SELECT r.`role_code` AS 角色, COUNT(rp.`permission_id`) AS 权限数
FROM `sys_role` r LEFT JOIN `sys_role_permission` rp ON rp.`role_id` = r.`id`
WHERE r.`deleted` = 0 GROUP BY r.`role_code` ORDER BY r.`id`;
