-- =============================================================
-- 智慧园区网络运维工单系统 —— 数据库结构脚本
-- 数据库：park_om   字符集：utf8mb4
-- 表数量：20（16 张核心业务表 + 4 张必要扩展表）
-- 扩展表说明：
--   sys_role_permission  角色-权限关联（RBAC 必需）
--   park_room            机房管理（园区信息管理要求）
--   sys_config           系统配置（系统管理要求）
--   maintenance_staff    运维人员档案（人员管理要求）
-- =============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- -------------------------------------------------------------
-- 1. 角色表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_role` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_code`   VARCHAR(32)  NOT NULL COMMENT '角色编码：ADMIN/MANAGER/ENGINEER/USER',
  `role_name`   VARCHAR(50)  NOT NULL COMMENT '角色名称',
  `description` VARCHAR(200) DEFAULT NULL COMMENT '角色描述',
  `sort`        INT          NOT NULL DEFAULT 0 COMMENT '排序',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统角色表';

-- -------------------------------------------------------------
-- 2. 用户表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`        VARCHAR(50)  NOT NULL COMMENT '登录账号',
  `password`        VARCHAR(100) NOT NULL COMMENT '密码（BCrypt）',
  `real_name`       VARCHAR(50)  NOT NULL COMMENT '真实姓名',
  `phone`           VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  `email`           VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
  `avatar`          VARCHAR(255) DEFAULT NULL COMMENT '头像地址',
  `dept_name`       VARCHAR(50)  DEFAULT NULL COMMENT '所属部门',
  `status`          TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
  `last_login_time` DATETIME     DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip`   VARCHAR(50)  DEFAULT NULL COMMENT '最后登录IP',
  `remark`          VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统用户表';

-- -------------------------------------------------------------
-- 3. 权限表（菜单 + 按钮 + 接口）
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_permission` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id`   BIGINT       NOT NULL DEFAULT 0 COMMENT '父级ID，0为顶级',
  `perm_name`   VARCHAR(50)  NOT NULL COMMENT '权限名称',
  `perm_code`   VARCHAR(100) DEFAULT NULL COMMENT '权限标识，如 device:add',
  `perm_type`   TINYINT      NOT NULL DEFAULT 2 COMMENT '类型：1目录 2菜单 3按钮',
  `path`        VARCHAR(200) DEFAULT NULL COMMENT '前端路由地址',
  `component`   VARCHAR(200) DEFAULT NULL COMMENT '前端组件路径',
  `icon`        VARCHAR(50)  DEFAULT NULL COMMENT '菜单图标',
  `sort`        INT          NOT NULL DEFAULT 0 COMMENT '排序',
  `visible`     TINYINT      NOT NULL DEFAULT 1 COMMENT '是否显示：1是 0否',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_parent_id` (`parent_id`),
  KEY `idx_perm_code` (`perm_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统权限表';

-- -------------------------------------------------------------
-- 4. 用户-角色关联表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user_role` (
  `id`          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     BIGINT   NOT NULL COMMENT '用户ID',
  `role_id`     BIGINT   NOT NULL COMMENT '角色ID',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`, `role_id`),
  KEY `idx_role_id` (`role_id`),
  CONSTRAINT `fk_user_role_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_user_role_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户角色关联表';

-- -------------------------------------------------------------
-- 5. 角色-权限关联表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_role_permission` (
  `id`            BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_id`       BIGINT   NOT NULL COMMENT '角色ID',
  `permission_id` BIGINT   NOT NULL COMMENT '权限ID',
  `create_time`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_perm` (`role_id`, `permission_id`),
  KEY `idx_permission_id` (`permission_id`),
  CONSTRAINT `fk_role_perm_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_role_perm_perm` FOREIGN KEY (`permission_id`) REFERENCES `sys_permission` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色权限关联表';

-- -------------------------------------------------------------
-- 6. 楼宇表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `park_building` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `building_code`  VARCHAR(32)  NOT NULL COMMENT '楼宇编号',
  `building_name`  VARCHAR(50)  NOT NULL COMMENT '楼宇名称',
  `building_type`  VARCHAR(20)  NOT NULL DEFAULT '办公' COMMENT '楼宇类型：办公/研发/教学/宿舍/综合',
  `floors_count`   INT          NOT NULL DEFAULT 1 COMMENT '楼层数',
  `address`        VARCHAR(200) DEFAULT NULL COMMENT '详细地址',
  `manager_name`   VARCHAR(50)  DEFAULT NULL COMMENT '楼宇负责人',
  `manager_phone`  VARCHAR(20)  DEFAULT NULL COMMENT '负责人电话',
  `description`    VARCHAR(500) DEFAULT NULL COMMENT '楼宇说明',
  `status`         TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1正常 0停用',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`        TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_building_code` (`building_code`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='园区楼宇表';

-- -------------------------------------------------------------
-- 7. 楼层表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `park_floor` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `building_id` BIGINT       NOT NULL COMMENT '所属楼宇',
  `floor_no`    INT          NOT NULL COMMENT '楼层号（负数表示地下）',
  `floor_name`  VARCHAR(50)  NOT NULL COMMENT '楼层名称',
  `area`        DECIMAL(10,2) DEFAULT NULL COMMENT '面积（㎡）',
  `usage_type`  VARCHAR(30)  DEFAULT NULL COMMENT '用途：办公/实验/机房/会议/公共',
  `description` VARCHAR(200) DEFAULT NULL COMMENT '说明',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_building_floor` (`building_id`, `floor_no`),
  KEY `idx_building_id` (`building_id`),
  CONSTRAINT `fk_floor_building` FOREIGN KEY (`building_id`) REFERENCES `park_building` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='园区楼层表';

-- -------------------------------------------------------------
-- 8. 机房 / 弱电间表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `park_room` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `building_id` BIGINT       NOT NULL COMMENT '所属楼宇',
  `floor_id`    BIGINT       NOT NULL COMMENT '所属楼层',
  `room_code`   VARCHAR(32)  NOT NULL COMMENT '机房编号',
  `room_name`   VARCHAR(50)  NOT NULL COMMENT '机房名称',
  `room_type`   VARCHAR(20)  NOT NULL DEFAULT '机房' COMMENT '类型：核心机房/楼层机房/弱电间/配线间',
  `area`        DECIMAL(10,2) DEFAULT NULL COMMENT '面积（㎡）',
  `temperature` DECIMAL(5,1) DEFAULT NULL COMMENT '温度（℃）',
  `humidity`    DECIMAL(5,1) DEFAULT NULL COMMENT '湿度（%）',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1正常 0停用',
  `remark`      VARCHAR(200) DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_room_code` (`room_code`),
  KEY `idx_building_floor` (`building_id`, `floor_id`),
  CONSTRAINT `fk_room_building` FOREIGN KEY (`building_id`) REFERENCES `park_building` (`id`),
  CONSTRAINT `fk_room_floor` FOREIGN KEY (`floor_id`) REFERENCES `park_floor` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='机房弱电间表';

-- -------------------------------------------------------------
-- 9. 设备类型表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `device_type` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `type_code`   VARCHAR(32)  NOT NULL COMMENT '类型编码',
  `type_name`   VARCHAR(50)  NOT NULL COMMENT '类型名称',
  `icon`        VARCHAR(50)  DEFAULT NULL COMMENT '图标标识',
  `description` VARCHAR(200) DEFAULT NULL COMMENT '说明',
  `sort`        INT          NOT NULL DEFAULT 0 COMMENT '排序',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_type_code` (`type_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='设备类型表';

-- -------------------------------------------------------------
-- 10. 网络设备表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `network_device` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `device_code`     VARCHAR(32)  NOT NULL COMMENT '设备编号',
  `device_name`     VARCHAR(80)  NOT NULL COMMENT '设备名称',
  `device_type_id`  BIGINT       NOT NULL COMMENT '设备类型',
  `brand`           VARCHAR(50)  DEFAULT NULL COMMENT '品牌',
  `model`           VARCHAR(80)  DEFAULT NULL COMMENT '型号',
  `ip_address`      VARCHAR(50)  DEFAULT NULL COMMENT 'IP 地址',
  `mac_address`     VARCHAR(50)  DEFAULT NULL COMMENT 'MAC 地址',
  `building_id`     BIGINT       DEFAULT NULL COMMENT '所属楼宇',
  `floor_id`        BIGINT       DEFAULT NULL COMMENT '所属楼层',
  `room_id`         BIGINT       DEFAULT NULL COMMENT '所属机房',
  `install_position` VARCHAR(100) DEFAULT NULL COMMENT '安装位置描述',
  `status`          TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1在线 0离线 2故障 3维修中',
  `firmware`        VARCHAR(50)  DEFAULT NULL COMMENT '固件版本',
  `port_count`      INT          DEFAULT NULL COMMENT '端口数（交换机/路由器）',
  `purchase_date`   DATE         DEFAULT NULL COMMENT '采购日期',
  `warranty_date`   DATE         DEFAULT NULL COMMENT '保修到期',
  `last_check_time` DATETIME     DEFAULT NULL COMMENT '最后检测时间',
  `remark`          VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_device_code` (`device_code`),
  KEY `idx_device_type` (`device_type_id`),
  KEY `idx_building_floor` (`building_id`, `floor_id`),
  KEY `idx_status` (`status`),
  KEY `idx_ip` (`ip_address`),
  KEY `idx_create_time` (`create_time`),
  CONSTRAINT `fk_device_type` FOREIGN KEY (`device_type_id`) REFERENCES `device_type` (`id`),
  CONSTRAINT `fk_device_building` FOREIGN KEY (`building_id`) REFERENCES `park_building` (`id`),
  CONSTRAINT `fk_device_floor` FOREIGN KEY (`floor_id`) REFERENCES `park_floor` (`id`),
  CONSTRAINT `fk_device_room` FOREIGN KEY (`room_id`) REFERENCES `park_room` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='网络设备表';

-- -------------------------------------------------------------
-- 11. 故障类型表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `fault_type` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `type_code`   VARCHAR(32)  NOT NULL COMMENT '类型编码',
  `type_name`   VARCHAR(50)  NOT NULL COMMENT '故障类型名称',
  `icon`        VARCHAR(50)  DEFAULT NULL COMMENT '图标',
  `description` VARCHAR(200) DEFAULT NULL COMMENT '说明',
  `sort`        INT          NOT NULL DEFAULT 0 COMMENT '排序',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fault_code` (`type_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='故障类型表';

-- -------------------------------------------------------------
-- 12. 运维工单表（核心）
-- 状态：10待审核 20待派单 30待接单 40处理中 50待验收 60已完成
--       70已驳回 80已取消 90已退回
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `maintenance_order` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_no`        VARCHAR(32)  NOT NULL COMMENT '工单编号',
  `title`           VARCHAR(100) NOT NULL COMMENT '工单标题',
  `fault_type_id`   BIGINT       NOT NULL COMMENT '故障类型',
  `fault_desc`      VARCHAR(1000) NOT NULL COMMENT '故障描述',
  `fault_images`    VARCHAR(2000) DEFAULT NULL COMMENT '故障图片，逗号分隔',
  `building_id`     BIGINT       DEFAULT NULL COMMENT '故障楼宇',
  `floor_id`        BIGINT       DEFAULT NULL COMMENT '故障楼层',
  `room_id`         BIGINT       DEFAULT NULL COMMENT '故障机房',
  `device_id`       BIGINT       DEFAULT NULL COMMENT '关联设备',
  `priority`        TINYINT      NOT NULL DEFAULT 3 COMMENT '优先级：1紧急 2高 3普通 4低',
  `status`          TINYINT      NOT NULL DEFAULT 10 COMMENT '工单状态',
  `source`          TINYINT      NOT NULL DEFAULT 1 COMMENT '来源：1用户报修 2告警转单 3巡检发现',
  `reporter_id`     BIGINT       NOT NULL COMMENT '报修人ID',
  `reporter_name`   VARCHAR(50)  NOT NULL COMMENT '报修人姓名',
  `reporter_phone`  VARCHAR(20)  DEFAULT NULL COMMENT '报修人电话',
  `audit_user_id`   BIGINT       DEFAULT NULL COMMENT '审核人ID',
  `audit_time`      DATETIME     DEFAULT NULL COMMENT '审核时间',
  `audit_remark`    VARCHAR(500) DEFAULT NULL COMMENT '审核意见',
  `dispatch_user_id` BIGINT      DEFAULT NULL COMMENT '派单人ID',
  `dispatch_time`   DATETIME     DEFAULT NULL COMMENT '派单时间',
  `engineer_id`     BIGINT       DEFAULT NULL COMMENT '处理工程师ID',
  `engineer_name`   VARCHAR(50)  DEFAULT NULL COMMENT '工程师姓名',
  `accept_time`     DATETIME     DEFAULT NULL COMMENT '接单时间',
  `finish_time`     DATETIME     DEFAULT NULL COMMENT '维修完成时间',
  `finish_desc`     VARCHAR(1000) DEFAULT NULL COMMENT '维修说明',
  `finish_images`   VARCHAR(2000) DEFAULT NULL COMMENT '维修图片',
  `verify_time`     DATETIME     DEFAULT NULL COMMENT '验收时间',
  `verify_remark`   VARCHAR(500) DEFAULT NULL COMMENT '验收意见',
  `expect_time`     DATETIME     DEFAULT NULL COMMENT '期望完成时间',
  `evaluated`       TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已评价：1是 0否',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_status` (`status`),
  KEY `idx_reporter` (`reporter_id`),
  KEY `idx_engineer` (`engineer_id`),
  KEY `idx_device` (`device_id`),
  KEY `idx_fault_type` (`fault_type_id`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_status_create` (`status`, `create_time`),
  CONSTRAINT `fk_order_fault_type` FOREIGN KEY (`fault_type_id`) REFERENCES `fault_type` (`id`),
  CONSTRAINT `fk_order_building` FOREIGN KEY (`building_id`) REFERENCES `park_building` (`id`),
  CONSTRAINT `fk_order_floor` FOREIGN KEY (`floor_id`) REFERENCES `park_floor` (`id`),
  CONSTRAINT `fk_order_room` FOREIGN KEY (`room_id`) REFERENCES `park_room` (`id`),
  CONSTRAINT `fk_order_device` FOREIGN KEY (`device_id`) REFERENCES `network_device` (`id`),
  CONSTRAINT `fk_order_reporter` FOREIGN KEY (`reporter_id`) REFERENCES `sys_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='运维工单表';

-- -------------------------------------------------------------
-- 13. 工单派单记录表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `order_dispatch` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id`       BIGINT       NOT NULL COMMENT '工单ID',
  `dispatcher_id`  BIGINT       NOT NULL COMMENT '派单人ID',
  `dispatcher_name` VARCHAR(50) NOT NULL COMMENT '派单人姓名',
  `engineer_id`    BIGINT       NOT NULL COMMENT '工程师ID',
  `engineer_name`  VARCHAR(50)  NOT NULL COMMENT '工程师姓名',
  `dispatch_type`  TINYINT      NOT NULL DEFAULT 1 COMMENT '类型：1首次派单 2转派',
  `dispatch_remark` VARCHAR(500) DEFAULT NULL COMMENT '派单说明',
  `accept_status`  TINYINT      NOT NULL DEFAULT 0 COMMENT '接单状态：0待接单 1已接单 2已拒绝',
  `accept_time`    DATETIME     DEFAULT NULL COMMENT '接单时间',
  `reject_reason`  VARCHAR(500) DEFAULT NULL COMMENT '拒绝原因',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '派单时间',
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_engineer_id` (`engineer_id`),
  KEY `idx_create_time` (`create_time`),
  CONSTRAINT `fk_dispatch_order` FOREIGN KEY (`order_id`) REFERENCES `maintenance_order` (`id`),
  CONSTRAINT `fk_dispatch_engineer` FOREIGN KEY (`engineer_id`) REFERENCES `sys_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工单派单记录表';

-- -------------------------------------------------------------
-- 14. 工单处理流转记录表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `order_process` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id`      BIGINT       NOT NULL COMMENT '工单ID',
  `process_type`  TINYINT      NOT NULL COMMENT '类型：1提交 2审核通过 3驳回 4派单 5接单 6处理 7完成 8验收 9评价 10退回 11取消',
  `operator_id`   BIGINT       NOT NULL COMMENT '操作人ID',
  `operator_name` VARCHAR(50)  NOT NULL COMMENT '操作人姓名',
  `operator_role` VARCHAR(30)  DEFAULT NULL COMMENT '操作人角色',
  `content`       VARCHAR(1000) DEFAULT NULL COMMENT '操作内容/说明',
  `images`        VARCHAR(2000) DEFAULT NULL COMMENT '图片',
  `old_status`    TINYINT      DEFAULT NULL COMMENT '变更前状态',
  `new_status`    TINYINT      DEFAULT NULL COMMENT '变更后状态',
  `cost_minutes`  INT          DEFAULT NULL COMMENT '本环节耗时（分钟）',
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '处理时间',
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_create_time` (`create_time`),
  CONSTRAINT `fk_process_order` FOREIGN KEY (`order_id`) REFERENCES `maintenance_order` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工单处理记录表';

-- -------------------------------------------------------------
-- 15. 工单评价表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `order_evaluation` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id`       BIGINT       NOT NULL COMMENT '工单ID',
  `user_id`        BIGINT       NOT NULL COMMENT '评价人ID',
  `user_name`      VARCHAR(50)  NOT NULL COMMENT '评价人姓名',
  `score`          TINYINT      NOT NULL COMMENT '综合评分 1-5',
  `attitude_score` TINYINT      DEFAULT NULL COMMENT '服务态度 1-5',
  `speed_score`    TINYINT      DEFAULT NULL COMMENT '响应速度 1-5',
  `quality_score`  TINYINT      DEFAULT NULL COMMENT '维修质量 1-5',
  `content`        VARCHAR(500) DEFAULT NULL COMMENT '评价内容',
  `reply_content`  VARCHAR(500) DEFAULT NULL COMMENT '管理员回复',
  `reply_time`     DATETIME     DEFAULT NULL COMMENT '回复时间',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评价时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_id` (`order_id`),
  KEY `idx_score` (`score`),
  CONSTRAINT `fk_eval_order` FOREIGN KEY (`order_id`) REFERENCES `maintenance_order` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工单评价表';

-- -------------------------------------------------------------
-- 16. 设备告警表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `device_alarm` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `alarm_no`      VARCHAR(32)  NOT NULL COMMENT '告警编号',
  `device_id`     BIGINT       DEFAULT NULL COMMENT '关联设备',
  `device_name`   VARCHAR(80)  DEFAULT NULL COMMENT '设备名称快照',
  `alarm_type`    TINYINT      NOT NULL DEFAULT 1 COMMENT '类型：1设备离线 2CPU异常 3端口异常 4网络中断 5流量异常 6硬件故障',
  `alarm_level`   TINYINT      NOT NULL DEFAULT 3 COMMENT '等级：1严重 2重要 3一般 4提示',
  `alarm_title`   VARCHAR(120) NOT NULL COMMENT '告警标题',
  `alarm_content` VARCHAR(500) DEFAULT NULL COMMENT '告警详情',
  `alarm_time`    DATETIME     NOT NULL COMMENT '告警时间',
  `status`        TINYINT      NOT NULL DEFAULT 0 COMMENT '状态：0未处理 1处理中 2已处理 3已忽略',
  `handler_id`    BIGINT       DEFAULT NULL COMMENT '处理人ID',
  `handler_name`  VARCHAR(50)  DEFAULT NULL COMMENT '处理人姓名',
  `handle_time`   DATETIME     DEFAULT NULL COMMENT '处理时间',
  `handle_remark` VARCHAR(500) DEFAULT NULL COMMENT '处理说明',
  `order_id`      BIGINT       DEFAULT NULL COMMENT '关联工单',
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_alarm_no` (`alarm_no`),
  KEY `idx_device_id` (`device_id`),
  KEY `idx_status` (`status`),
  KEY `idx_alarm_level` (`alarm_level`),
  KEY `idx_alarm_time` (`alarm_time`),
  CONSTRAINT `fk_alarm_device` FOREIGN KEY (`device_id`) REFERENCES `network_device` (`id`),
  CONSTRAINT `fk_alarm_order` FOREIGN KEY (`order_id`) REFERENCES `maintenance_order` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='设备告警表';

-- -------------------------------------------------------------
-- 17. 操作日志表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `operation_log` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`         BIGINT       DEFAULT NULL COMMENT '操作人ID',
  `username`        VARCHAR(50)  DEFAULT NULL COMMENT '操作人账号',
  `real_name`       VARCHAR(50)  DEFAULT NULL COMMENT '操作人姓名',
  `module`          VARCHAR(50)  DEFAULT NULL COMMENT '所属模块',
  `operation`       VARCHAR(100) DEFAULT NULL COMMENT '操作描述',
  `request_method`  VARCHAR(10)  DEFAULT NULL COMMENT '请求方式',
  `request_url`     VARCHAR(255) DEFAULT NULL COMMENT '请求地址',
  `request_param`   TEXT         DEFAULT NULL COMMENT '请求参数',
  `response_result` TEXT         DEFAULT NULL COMMENT '响应结果',
  `ip`              VARCHAR(50)  DEFAULT NULL COMMENT '操作IP',
  `status`          TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1成功 0失败',
  `error_msg`       VARCHAR(1000) DEFAULT NULL COMMENT '错误信息',
  `cost_time`       BIGINT       DEFAULT NULL COMMENT '耗时（毫秒）',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='操作日志表';

-- -------------------------------------------------------------
-- 18. 登录日志表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `login_log` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`    BIGINT       DEFAULT NULL COMMENT '用户ID',
  `username`   VARCHAR(50)  NOT NULL COMMENT '登录账号',
  `ip`         VARCHAR(50)  DEFAULT NULL COMMENT '登录IP',
  `browser`    VARCHAR(100) DEFAULT NULL COMMENT '浏览器',
  `os`         VARCHAR(100) DEFAULT NULL COMMENT '操作系统',
  `status`     TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1成功 0失败',
  `msg`        VARCHAR(200) DEFAULT NULL COMMENT '提示信息',
  `login_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '登录时间',
  PRIMARY KEY (`id`),
  KEY `idx_username` (`username`),
  KEY `idx_login_time` (`login_time`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='登录日志表';

-- -------------------------------------------------------------
-- 19. 系统配置表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_config` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key`   VARCHAR(64)  NOT NULL COMMENT '配置键',
  `config_name`  VARCHAR(64)  NOT NULL COMMENT '配置名称',
  `config_value` VARCHAR(500) DEFAULT NULL COMMENT '配置值',
  `config_type`  VARCHAR(20)  NOT NULL DEFAULT 'string' COMMENT '值类型：string/number/boolean/json',
  `remark`       VARCHAR(200) DEFAULT NULL COMMENT '说明',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统配置表';

-- -------------------------------------------------------------
-- 20. 运维人员档案表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `maintenance_staff` (
  `id`               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`          BIGINT       NOT NULL COMMENT '关联用户ID',
  `staff_no`         VARCHAR(32)  NOT NULL COMMENT '工号',
  `skill_tags`       VARCHAR(200) DEFAULT NULL COMMENT '技术专长，逗号分隔',
  `service_area`     VARCHAR(200) DEFAULT NULL COMMENT '负责区域（楼宇名称）',
  `staff_level`      VARCHAR(20)  NOT NULL DEFAULT '初级' COMMENT '等级：初级/中级/高级/专家',
  `work_status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1空闲 2忙碌 3休假 0离职',
  `join_date`        DATE         DEFAULT NULL COMMENT '入职日期',
  `total_orders`     INT          NOT NULL DEFAULT 0 COMMENT '累计工单数',
  `completed_orders` INT          NOT NULL DEFAULT 0 COMMENT '完成工单数',
  `avg_score`        DECIMAL(3,1) NOT NULL DEFAULT 5.0 COMMENT '平均评分',
  `avg_duration`     INT          NOT NULL DEFAULT 0 COMMENT '平均处理时长（分钟）',
  `create_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`),
  UNIQUE KEY `uk_staff_no` (`staff_no`),
  KEY `idx_work_status` (`work_status`),
  CONSTRAINT `fk_staff_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='运维人员档案表';

SET FOREIGN_KEY_CHECKS = 1;
