-- =============================================================
-- 智慧园区网络运维工单系统 —— 初始化演示数据
-- 执行顺序：01-schema.sql → 02-init-data.sql
-- 说明：时间基于 NOW() 动态生成，保证演示时数据始终处于"最近一个月"
-- =============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

TRUNCATE TABLE `order_evaluation`;
TRUNCATE TABLE `order_process`;
TRUNCATE TABLE `order_dispatch`;
TRUNCATE TABLE `device_alarm`;
TRUNCATE TABLE `maintenance_order`;
TRUNCATE TABLE `operation_log`;
TRUNCATE TABLE `login_log`;
TRUNCATE TABLE `maintenance_staff`;
TRUNCATE TABLE `network_device`;
TRUNCATE TABLE `park_room`;
TRUNCATE TABLE `park_floor`;
TRUNCATE TABLE `park_building`;
TRUNCATE TABLE `fault_type`;
TRUNCATE TABLE `device_type`;
TRUNCATE TABLE `sys_role_permission`;
TRUNCATE TABLE `sys_user_role`;
TRUNCATE TABLE `sys_permission`;
TRUNCATE TABLE `sys_user`;
TRUNCATE TABLE `sys_role`;
TRUNCATE TABLE `sys_config`;

SET FOREIGN_KEY_CHECKS = 1;

-- -------------------------------------------------------------
-- 1. 角色（四种）
-- -------------------------------------------------------------
INSERT INTO `sys_role` (`id`, `role_code`, `role_name`, `description`, `sort`, `status`) VALUES
(1, 'ADMIN',    '系统管理员', '负责用户管理、角色权限、系统配置与日志审计', 1, 1),
(2, 'MANAGER',  '园区管理员', '负责网络设备管理、工单审核、派单与告警管理', 2, 1),
(3, 'ENGINEER', '运维工程师', '负责接单、故障处理与维修记录填写', 3, 1),
(4, 'USER',     '普通用户',   '园区内用户，可提交报修、查询进度、验收评价', 4, 1);

-- -------------------------------------------------------------
-- 2. 用户（演示密码统一为 123456，BCrypt 加密）
-- -------------------------------------------------------------
INSERT INTO `sys_user` (`id`, `username`, `password`, `real_name`, `phone`, `email`, `dept_name`, `status`, `remark`) VALUES
(1, 'admin',     '$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W', '系统管理员', '13800000001', 'admin@park.com',    '信息中心',   1, '内置超级管理员'),
(2, 'manager',   '$2a$10$QCu29RSi3ktpELhrPOJHR./2XoxwHXplw1PADLwBr5tkiGobrd6HK', '张建国',     '13800000002', 'manager@park.com',  '园区管理部', 1, '园区网络运维负责人'),
(3, 'engineer',  '$2a$10$kQ43cbnCb41zuz5g39MX1OGCZr2aFLeHt2lXeafbMC6J0xtYjfPMK', '李明',       '13800000003', 'liming@park.com',   '运维组',     1, '网络工程师，负责 A 栋'),
(4, 'user',      '$2a$10$r7CpF3O6BBoLYQilp3QCLe9fV16Kht0prNzr1rFVUr.OxnqzHTIha', '王芳',       '13800000004', 'wangfang@park.com', '研发一部',   1, '普通报修用户'),
(5, 'engineer2', '$2a$10$9dXOv5xxHzZCda/I/meC.uvRFNXZxCn4jD9U.g9OXLGHeYWqKp6Sq', '陈强',       '13800000005', 'chenqiang@park.com','运维组',     1, '网络工程师，负责 B 栋'),
(6, 'engineer3', '$2a$10$f1Zsuy2uXizPotxT7Cgz6ubINz9iskaMc2blMWOnmDiM..JF7VO.u', '刘伟',       '13800000006', 'liuwei@park.com',   '运维组',     1, '硬件工程师，负责 C 栋'),
(7, 'user2',     '$2a$10$r7CpF3O6BBoLYQilp3QCLe9fV16Kht0prNzr1rFVUr.OxnqzHTIha', '赵敏',       '13800000007', 'zhaomin@park.com',  '行政部',     1, NULL),
(8, 'user3',     '$2a$10$r7CpF3O6BBoLYQilp3QCLe9fV16Kht0prNzr1rFVUr.OxnqzHTIha', '孙磊',       '13800000008', 'sunlei@park.com',   '研发二部',   1, NULL);

-- -------------------------------------------------------------
-- 3. 用户角色
-- -------------------------------------------------------------
INSERT INTO `sys_user_role` (`user_id`, `role_id`) VALUES
(1, 1), (2, 2), (3, 3), (4, 4), (5, 3), (6, 3), (7, 4), (8, 4);

-- -------------------------------------------------------------
-- 4. 权限（目录 / 菜单 / 按钮）
-- -------------------------------------------------------------
INSERT INTO `sys_permission` (`id`, `parent_id`, `perm_name`, `perm_code`, `perm_type`, `path`, `component`, `icon`, `sort`, `visible`, `status`) VALUES
(1,  0, '智慧园区监控', 'dashboard:view',    2, '/dashboard',      'dashboard/index',  'Monitor',       1, 1, 1),
(2,  0, '监控大屏',     'screen:view',       2, '/screen',         'screen/index',     'DataBoard',     2, 1, 1),
(10, 0, '设备运维',     NULL,                1, NULL,              NULL,               'Cpu',           3, 1, 1),
(11, 10, '网络设备管理', 'device:view',       2, '/device/list',    'device/index',     'Platform',      1, 1, 1),
(12, 10, '故障告警',     'alarm:view',        2, '/alarm/list',     'alarm/index',      'Warning',       2, 1, 1),
(20, 0, '工单中心',     NULL,                1, NULL,              NULL,               'Tickets',       4, 1, 1),
(21, 20, '工单列表',     'order:view',        2, '/order/list',     'order/index',      'List',          1, 1, 1),
(22, 20, '提交报修',     'order:create',      2, '/order/create',   'order/create',     'EditPen',       2, 1, 1),
(23, 20, '我的工单',     'order:mine',        2, '/order/mine',     'order/mine',       'Document',      3, 1, 1),
(24, 20, '工单审核',     'order:audit',       3, NULL,              NULL,               NULL,            4, 1, 1),
(25, 20, '工单派单',     'order:dispatch',    3, NULL,              NULL,               NULL,            5, 1, 1),
(26, 20, '工程师接单',   'order:accept',      3, NULL,              NULL,               NULL,            6, 1, 1),
(27, 20, '维修处理',     'order:handle',      3, NULL,              NULL,               NULL,            7, 1, 1),
(28, 20, '用户验收',     'order:verify',      3, NULL,              NULL,               NULL,            8, 1, 1),
(29, 20, '工单评价',     'order:evaluate',    3, NULL,              NULL,               NULL,            9, 1, 1),
(30, 0, '园区资源',     NULL,                1, NULL,              NULL,               'OfficeBuilding',31, 1, 1),
(31, 30, '园区楼宇',     'park:view',         2, '/park/building',  'park/building',    'House',         1, 1, 1),
(32, 30, '运维人员',     'engineer:view',     2, '/engineer/list',  'engineer/index',   'UserFilled',    2, 1, 1),
(40, 0, '数据分析',     'statistics:view',   2, '/statistics',     'statistics/index','TrendCharts',   6, 1, 1),
(50, 0, '系统管理',     NULL,                1, NULL,              NULL,               'Setting',       7, 1, 1),
(51, 50, '用户管理',     'user:view',         2, '/system/user',    'system/user',      'User',          1, 1, 1),
(52, 50, '角色权限',     'role:view',         2, '/system/role',    'system/role',      'Key',           2, 1, 1),
(53, 50, '操作日志',     'log:view',          2, '/system/log',     'system/log',       'Memo',          3, 1, 1),
(54, 50, '系统配置',     'config:view',       2, '/system/config',  'system/config',    'Tools',         4, 1, 1),
(60, 11, '设备新增',     'device:add',        3, NULL,              NULL,               NULL,            1, 1, 1),
(61, 11, '设备编辑',     'device:edit',       3, NULL,              NULL,               NULL,            2, 1, 1),
(62, 11, '设备删除',     'device:delete',     3, NULL,              NULL,               NULL,            3, 1, 1),
(63, 12, '告警处理',     'alarm:handle',      3, NULL,              NULL,               NULL,            1, 1, 1),
(64, 51, '用户新增',     'user:add',          3, NULL,              NULL,               NULL,            1, 1, 1),
(65, 51, '用户编辑',     'user:edit',         3, NULL,              NULL,               NULL,            2, 1, 1),
(66, 51, '用户删除',     'user:delete',       3, NULL,              NULL,               NULL,            3, 1, 1);

-- -------------------------------------------------------------
-- 5. 角色权限分配
-- -------------------------------------------------------------
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 1, `id` FROM `sys_permission`;

INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 2, `id` FROM `sys_permission`
WHERE `id` IN (1,2,10,11,12,20,21,24,25,28,30,31,32,40,60,61,62,63);

INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 3, `id` FROM `sys_permission`
WHERE `id` IN (1,2,10,11,12,20,21,23,26,27,40,63);

INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 4, `id` FROM `sys_permission`
WHERE `id` IN (1,20,22,23,28,29);

-- -------------------------------------------------------------
-- 6. 园区楼宇
-- -------------------------------------------------------------
INSERT INTO `park_building` (`id`, `building_code`, `building_name`, `building_type`, `floors_count`, `address`, `manager_name`, `manager_phone`, `description`, `status`) VALUES
(1, 'A', '研发楼A栋', '研发', 6, '智慧园区东区 1 号', '张建国', '13800000002', '研发部门主楼，1 层为核心机房与出口网络区域', 1),
(2, 'B', '行政楼B栋', '办公', 5, '智慧园区中区 2 号', '周敏',   '13800000012', '行政、人事、财务办公区域', 1),
(3, 'C', '综合楼C栋', '综合', 4, '智慧园区西区 3 号', '吴涛',   '13800000013', '会议、培训、展示与部分服务器托管', 1);

-- -------------------------------------------------------------
-- 7. 楼层
-- -------------------------------------------------------------
INSERT INTO `park_floor` (`id`, `building_id`, `floor_no`, `floor_name`, `area`, `usage_type`, `description`) VALUES
(1,  1, 1, 'A栋1层', 1200.00, '机房', '核心机房、网络出口'),
(2,  1, 2, 'A栋2层', 1100.00, '办公', '研发一部'),
(3,  1, 3, 'A栋3层', 1100.00, '办公', '研发二部'),
(4,  1, 4, 'A栋4层', 1100.00, '实验', '测试实验室'),
(5,  1, 5, 'A栋5层', 1100.00, '办公', '产品与设计部'),
(6,  1, 6, 'A栋6层', 1100.00, '会议', '多功能会议室'),
(7,  2, 1, 'B栋1层', 1000.00, '公共', '大厅、接待、安保'),
(8,  2, 2, 'B栋2层', 950.00,  '办公', '行政部、会议室'),
(9,  2, 3, 'B栋3层', 950.00,  '办公', '人事部、财务部'),
(10, 2, 4, 'B栋4层', 950.00,  '办公', '法务与采购'),
(11, 2, 5, 'B栋5层', 950.00,  '会议', '培训室'),
(12, 3, 1, 'C栋1层', 900.00,  '公共', '展示大厅、配线间'),
(13, 3, 2, 'C栋2层', 900.00,  '会议', '中小会议室'),
(14, 3, 3, 'C栋3层', 900.00,  '机房', '托管服务器区'),
(15, 3, 4, 'C栋4层', 900.00,  '办公', '园区运营办公室');

-- -------------------------------------------------------------
-- 8. 机房 / 弱电间
-- -------------------------------------------------------------
INSERT INTO `park_room` (`id`, `building_id`, `floor_id`, `room_code`, `room_name`, `room_type`, `area`, `temperature`, `humidity`, `status`, `remark`) VALUES
(1, 1, 1,  'A-CORE-01', 'A栋核心机房',  '核心机房', 120.00, 22.5, 45.0, 1, '园区网络核心，含核心交换机与出口设备'),
(2, 1, 2,  'A-F2-01',   'A栋2层机房',   '楼层机房', 24.00,  24.0, 48.0, 1, '研发一部接入汇聚'),
(3, 1, 3,  'A-F3-01',   'A栋3层机房',   '楼层机房', 24.00,  24.2, 47.5, 1, '研发二部接入汇聚'),
(4, 2, 7,  'B-F1-01',   'B栋1层机房',   '楼层机房', 30.00,  23.8, 50.0, 1, '行政楼接入汇聚'),
(5, 2, 8,  'B-F2-01',   'B栋2层弱电间', '弱电间',   12.00,  25.1, 52.0, 1, '会议室无线覆盖'),
(6, 3, 12, 'C-F1-01',   'C栋1层配线间', '配线间',   15.00,  25.5, 53.0, 1, '综合楼接入');

-- -------------------------------------------------------------
-- 9. 设备类型
-- -------------------------------------------------------------
INSERT INTO `device_type` (`id`, `type_code`, `type_name`, `icon`, `description`, `sort`, `status`) VALUES
(1, 'SWITCH',   '交换机',   'Switch',     '核心 / 汇聚 / 接入交换机', 1, 1),
(2, 'ROUTER',   '路由器',   'Connection', '出口与汇聚路由设备',       2, 1),
(3, 'AP',       '无线AP',   'Wifi',       '无线接入点',               3, 1),
(4, 'FIREWALL', '防火墙',   'Lock',       '边界安全防护设备',         4, 1),
(5, 'SERVER',   '服务器',   'Cpu',        '业务与基础设施服务器',     5, 1);

-- -------------------------------------------------------------
-- 10. 故障类型
-- -------------------------------------------------------------
INSERT INTO `fault_type` (`id`, `type_code`, `type_name`, `icon`, `description`, `sort`, `status`) VALUES
(1, 'NET_DOWN',     '网络中断',   'CloseBold', '整片区域或单点完全无法联网', 1, 1),
(2, 'DEVICE_FAULT', '设备故障',   'Warning',   '交换机 / 路由器 / AP 等设备异常', 2, 1),
(3, 'SLOW_NET',     '网络缓慢',   'Timer',     '访问内网或外网明显变慢', 3, 1),
(4, 'NO_INTERNET',  '无法上网',   'Link',      '能连内网但无法访问互联网', 4, 1),
(5, 'WIFI_WEAK',    'WiFi信号弱', 'Wifi',      '无线覆盖不足、频繁掉线', 5, 1),
(6, 'IP_CONFLICT',  'IP地址冲突', 'Share',     '地址冲突导致断网', 6, 1),
(7, 'HARDWARE',     '硬件损坏',   'Tools',     '设备硬件、端口、光模块损坏', 7, 1),
(8, 'OTHER',        '其他问题',   'More',      '未归类的其他故障', 8, 1);

-- -------------------------------------------------------------
-- 11. 网络设备（40 台）
-- 状态：1在线 0离线 2故障 3维修中
-- -------------------------------------------------------------
INSERT INTO `network_device` (`id`, `device_code`, `device_name`, `device_type_id`, `brand`, `model`, `ip_address`, `mac_address`, `building_id`, `floor_id`, `room_id`, `install_position`, `status`, `firmware`, `port_count`, `purchase_date`, `warranty_date`, `last_check_time`, `remark`) VALUES
-- A 栋核心区
(1,  'SW-CORE-01', 'A栋核心交换机-01', 1, '华为',   'S12700E-8',    '10.10.1.1',  '00-1A-2B-01-00-01', 1, 1, 1, 'A栋1层核心机房 机柜A-01', 1, 'V200R021C00', 48, '2023-03-15', '2028-03-15', DATE_SUB(NOW(), INTERVAL 3 MINUTE),  '园区主核心，承载全网三层转发'),
(2,  'SW-CORE-02', 'A栋核心交换机-02', 1, '华为',   'S12700E-8',    '10.10.1.2',  '00-1A-2B-01-00-02', 1, 1, 1, 'A栋1层核心机房 机柜A-02', 1, 'V200R021C00', 48, '2023-03-15', '2028-03-15', DATE_SUB(NOW(), INTERVAL 4 MINUTE),  '核心堆叠备机'),
(3,  'FW-01',      '园区出口防火墙-01', 4, '深信服', 'AF-2000-FH2130','10.10.1.10', '00-1A-2B-01-00-10', 1, 1, 1, 'A栋1层核心机房 机柜A-03', 1, 'AF 8.0.35', NULL, '2023-05-20', '2027-05-20', DATE_SUB(NOW(), INTERVAL 2 MINUTE),  '互联网出口安全网关'),
(4,  'FW-02',      '园区出口防火墙-02', 4, '深信服', 'AF-2000-FH2130','10.10.1.11', '00-1A-2B-01-00-11', 1, 1, 1, 'A栋1层核心机房 机柜A-03', 0, 'AF 8.0.32', NULL, '2023-05-20', '2027-05-20', DATE_SUB(NOW(), INTERVAL 95 MINUTE), '双机热备备机，当前心跳异常'),
(5,  'RT-A-01',    'A栋出口路由器',    2, '华为',   'AR6300',       '10.10.1.20', '00-1A-2B-01-00-20', 1, 1, 1, 'A栋1层核心机房 机柜A-04', 1, 'V300R022C00', 8,  '2023-03-15', '2028-03-15', DATE_SUB(NOW(), INTERVAL 5 MINUTE),  '对接运营商专线'),
(6,  'SRV-A-01',   '业务应用服务器-01', 5, '浪潮',   'NF5280M6',     '10.10.1.101','00-1A-2B-01-01-01', 1, 1, 1, 'A栋1层核心机房 机柜B-01', 1, 'BIOS 2.8.1', NULL, '2022-11-10', '2026-11-10', DATE_SUB(NOW(), INTERVAL 8 MINUTE),  '园区门户与工单系统应用'),
(7,  'SRV-A-02',   '数据库服务器-01',   5, '浪潮',   'NF5280M6',     '10.10.1.102','00-1A-2B-01-01-02', 1, 1, 1, 'A栋1层核心机房 机柜B-02', 1, 'BIOS 2.8.1', NULL, '2022-11-10', '2026-11-10', DATE_SUB(NOW(), INTERVAL 8 MINUTE),  'MySQL 主库'),
(8,  'SRV-A-03',   '备份服务器-01',     5, '戴尔',   'PowerEdge R750','10.10.1.103','00-1A-2B-01-01-03', 1, 1, 1, 'A栋1层核心机房 机柜B-03', 1, 'BIOS 1.9.2', NULL, '2023-02-18', '2027-02-18', DATE_SUB(NOW(), INTERVAL 12 MINUTE), '每日增量备份'),
-- A 栋楼层接入
(9,  'SW-A-F2-01', 'A栋2层接入交换机', 1, '华三',   'S5130S-52P-EI','10.10.1.31', '00-1A-2B-02-00-01', 1, 2, 2, 'A栋2层机房 机柜A2-01', 1, 'V7.1.070', 52, '2023-07-05', '2028-07-05', DATE_SUB(NOW(), INTERVAL 6 MINUTE),  '研发一部接入'),
(10, 'AP-A-F2-01', 'A栋2层AP-东区',    3, '锐捷',   'RG-AP840-I',   '10.10.1.51', '00-1A-2B-02-01-01', 1, 2, 2, 'A栋2层东侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 10 MINUTE), NULL),
(11, 'AP-A-F2-02', 'A栋2层AP-西区',    3, '锐捷',   'RG-AP840-I',   '10.10.1.52', '00-1A-2B-02-01-02', 1, 2, 2, 'A栋2层西侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 11 MINUTE), NULL),
(12, 'AP-A-F2-03', 'A栋2层AP-会议室',  3, '锐捷',   'RG-AP840-I',   '10.10.1.53', '00-1A-2B-02-01-03', 1, 2, 2, 'A栋2层 201 会议室', 0, 'AP 3.0.5', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 130 MINUTE),'PoE 供电异常，已离线'),
(13, 'SW-A-F3-01', 'A栋3层接入交换机', 1, '华三',   'S5130S-52P-EI','10.10.1.32', '00-1A-2B-03-00-01', 1, 3, 3, 'A栋3层机房 机柜A3-01', 2, 'V7.1.070', 52, '2023-07-05', '2028-07-05', DATE_SUB(NOW(), INTERVAL 20 MINUTE), '反复重启，疑电源模块故障'),
(14, 'AP-A-F3-01', 'A栋3层AP-东区',    3, '锐捷',   'RG-AP840-I',   '10.10.1.54', '00-1A-2B-03-01-01', 1, 3, 3, 'A栋3层东侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 9 MINUTE),  NULL),
(15, 'AP-A-F3-02', 'A栋3层AP-西区',    3, '锐捷',   'RG-AP840-I',   '10.10.1.55', '00-1A-2B-03-01-02', 1, 3, 3, 'A栋3层西侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 9 MINUTE),  NULL),
(16, 'AP-A-F3-03', 'A栋3层AP-会议室',  3, '锐捷',   'RG-AP840-I',   '10.10.1.56', '00-1A-2B-03-01-03', 1, 3, 3, 'A栋3层 301 会议室', 1, 'AP 3.0.8', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 9 MINUTE),  NULL),
(17, 'SW-A-F4-01', 'A栋4层接入交换机', 1, '华三',   'S5130S-52P-EI','10.10.1.33', '00-1A-2B-04-00-01', 1, 4, NULL, 'A栋4层弱电井 机柜A4-01', 1, 'V7.1.070', 52, '2023-07-05', '2028-07-05', DATE_SUB(NOW(), INTERVAL 15 MINUTE), '测试实验室接入'),
(18, 'AP-A-F4-01', 'A栋4层AP-东区',    3, '锐捷',   'RG-AP840-I',   '10.10.1.57', '00-1A-2B-04-01-01', 1, 4, NULL, 'A栋4层东侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 15 MINUTE), NULL),
(19, 'AP-A-F4-02', 'A栋4层AP-西区',    3, '锐捷',   'RG-AP840-I',   '10.10.1.58', '00-1A-2B-04-01-02', 1, 4, NULL, 'A栋4层西侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 15 MINUTE), NULL),
(20, 'SW-A-F5-01', 'A栋5层接入交换机', 1, '华三',   'S5130S-52P-EI','10.10.1.34', '00-1A-2B-05-00-01', 1, 5, NULL, 'A栋5层弱电井 机柜A5-01', 1, 'V7.1.070', 52, '2023-07-05', '2028-07-05', DATE_SUB(NOW(), INTERVAL 18 MINUTE), NULL),
(21, 'AP-A-F5-01', 'A栋5层AP-东区',    3, '锐捷',   'RG-AP840-I',   '10.10.1.59', '00-1A-2B-05-01-01', 1, 5, NULL, 'A栋5层东侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 18 MINUTE), NULL),
(22, 'AP-A-F5-02', 'A栋5层AP-西区',    3, '锐捷',   'RG-AP840-I',   '10.10.1.60', '00-1A-2B-05-01-02', 1, 5, NULL, 'A栋5层西侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-07-05', '2027-07-05', DATE_SUB(NOW(), INTERVAL 18 MINUTE), NULL),
-- B 栋
(23, 'RT-B-01',    'B栋汇聚路由器',    2, '华为',   'AR6120',       '10.10.2.20', '00-1A-2B-11-00-20', 2, 7, 4, 'B栋1层机房 机柜B1-01', 1, 'V300R022C00', 4,  '2023-08-12', '2028-08-12', DATE_SUB(NOW(), INTERVAL 7 MINUTE),  'B栋汇聚上联'),
(24, 'SW-B-F1-01', 'B栋1层接入交换机', 1, '华三',   'S5130S-28P-EI','10.10.2.31', '00-1A-2B-11-00-01', 2, 7, 4, 'B栋1层机房 机柜B1-02', 1, 'V7.1.070', 28, '2023-08-12', '2028-08-12', DATE_SUB(NOW(), INTERVAL 7 MINUTE),  NULL),
(25, 'SW-B-F2-01', 'B栋2层接入交换机', 1, '华三',   'S5130S-28P-EI','10.10.2.32', '00-1A-2B-12-00-01', 2, 8, 5, 'B栋2层弱电间 机柜B2-01', 1, 'V7.1.070', 28, '2023-08-12', '2028-08-12', DATE_SUB(NOW(), INTERVAL 13 MINUTE), NULL),
(26, 'AP-B-F2-01', 'B栋2层AP-会议室',  3, '锐捷',   'RG-AP820-L',   '10.10.2.51', '00-1A-2B-12-01-01', 2, 8, 5, 'B栋2层 202 会议室', 2, 'AP 3.0.6', NULL, '2023-08-12', '2027-08-12', DATE_SUB(NOW(), INTERVAL 25 MINUTE), '频繁掉线，待更换'),
(27, 'AP-B-F2-02', 'B栋2层AP-办公区',  3, '锐捷',   'RG-AP820-L',   '10.10.2.52', '00-1A-2B-12-01-02', 2, 8, 5, 'B栋2层办公区吊顶', 1, 'AP 3.0.8', NULL, '2023-08-12', '2027-08-12', DATE_SUB(NOW(), INTERVAL 13 MINUTE), NULL),
(28, 'SW-B-F3-01', 'B栋3层接入交换机', 1, '华三',   'S5130S-28P-EI','10.10.2.33', '00-1A-2B-13-00-01', 2, 9, NULL, 'B栋3层弱电井 机柜B3-01', 1, 'V7.1.070', 28, '2023-08-12', '2028-08-12', DATE_SUB(NOW(), INTERVAL 16 MINUTE), NULL),
(29, 'AP-B-F3-01', 'B栋3层AP-东区',    3, '锐捷',   'RG-AP820-L',   '10.10.2.53', '00-1A-2B-13-01-01', 2, 9, NULL, 'B栋3层东侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-08-12', '2027-08-12', DATE_SUB(NOW(), INTERVAL 16 MINUTE), NULL),
(30, 'AP-B-F3-02', 'B栋3层AP-西区',    3, '锐捷',   'RG-AP820-L',   '10.10.2.54', '00-1A-2B-13-01-02', 2, 9, NULL, 'B栋3层西侧走廊吊顶', 1, 'AP 3.0.8', NULL, '2023-08-12', '2027-08-12', DATE_SUB(NOW(), INTERVAL 16 MINUTE), NULL),
(31, 'SW-B-F4-01', 'B栋4层接入交换机', 1, '华三',   'S5130S-28P-EI','10.10.2.34', '00-1A-2B-14-00-01', 2, 10, NULL,'B栋4层弱电井 机柜B4-01', 1, 'V7.1.070', 28, '2023-08-12', '2028-08-12', DATE_SUB(NOW(), INTERVAL 19 MINUTE), NULL),
(32, 'AP-B-F4-01', 'B栋4层AP-办公区',  3, '锐捷',   'RG-AP820-L',   '10.10.2.55', '00-1A-2B-14-01-01', 2, 10, NULL,'B栋4层办公区吊顶', 1, 'AP 3.0.8', NULL, '2023-08-12', '2027-08-12', DATE_SUB(NOW(), INTERVAL 19 MINUTE), NULL),
-- C 栋
(33, 'SW-C-F1-01', 'C栋1层接入交换机', 1, '华三',   'S5130S-28P-EI','10.10.3.31', '00-1A-2B-21-00-01', 3, 12, 6, 'C栋1层配线间 机柜C1-01', 3, 'V7.1.070', 28, '2023-09-20', '2028-09-20', DATE_SUB(NOW(), INTERVAL 40 MINUTE), '端口模块更换中'),
(34, 'AP-C-F1-01', 'C栋1层AP-大厅',    3, '锐捷',   'RG-AP840-I',   '10.10.3.51', '00-1A-2B-21-01-01', 3, 12, 6, 'C栋1层大厅吊顶', 1, 'AP 3.0.8', NULL, '2023-09-20', '2027-09-20', DATE_SUB(NOW(), INTERVAL 20 MINUTE), NULL),
(35, 'AP-C-F1-02', 'C栋1层AP-展示区',  3, '锐捷',   'RG-AP840-I',   '10.10.3.52', '00-1A-2B-21-01-02', 3, 12, 6, 'C栋1层展示区吊顶', 1, 'AP 3.0.8', NULL, '2023-09-20', '2027-09-20', DATE_SUB(NOW(), INTERVAL 20 MINUTE), NULL),
(36, 'SW-C-F2-01', 'C栋2层接入交换机', 1, '华三',   'S5130S-28P-EI','10.10.3.32', '00-1A-2B-22-00-01', 3, 13, NULL,'C栋2层弱电井 机柜C2-01', 1, 'V7.1.070', 28, '2023-09-20', '2028-09-20', DATE_SUB(NOW(), INTERVAL 21 MINUTE), NULL),
(37, 'AP-C-F2-01', 'C栋2层AP-会议室',  3, '锐捷',   'RG-AP840-I',   '10.10.3.53', '00-1A-2B-22-01-01', 3, 13, NULL,'C栋2层会议室吊顶', 1, 'AP 3.0.8', NULL, '2023-09-20', '2027-09-20', DATE_SUB(NOW(), INTERVAL 21 MINUTE), NULL),
(38, 'SW-C-F3-01', 'C栋3层接入交换机', 1, '华三',   'S5130S-28P-EI','10.10.3.33', '00-1A-2B-23-00-01', 3, 14, NULL,'C栋3层托管机房 机柜C3-01', 1, 'V7.1.070', 28, '2023-09-20', '2028-09-20', DATE_SUB(NOW(), INTERVAL 22 MINUTE), '托管服务器区接入'),
(39, 'SRV-C-01',   '托管服务器-01',    5, '华为',   'FusionServer 2288H','10.10.3.101','00-1A-2B-23-01-01',3, 14, NULL,'C栋3层托管机房 机柜C3-02', 1, 'BIOS 2.6.3', NULL, '2023-09-20', '2026-09-20', DATE_SUB(NOW(), INTERVAL 22 MINUTE), '已过保，需关注'),
(40, 'SRV-C-02',   '托管服务器-02',    5, '华为',   'FusionServer 2288H','10.10.3.102','00-1A-2B-23-01-02',3, 14, NULL,'C栋3层托管机房 机柜C3-03', 1, 'BIOS 2.6.3', NULL, '2023-09-20', '2026-09-20', DATE_SUB(NOW(), INTERVAL 22 MINUTE), '已过保，需关注');

-- -------------------------------------------------------------
-- 12. 运维工单（36 条，覆盖全部状态）
-- 状态：10待审核 20待派单 30待接单 40处理中 50待验收 60已完成 70已驳回 80已取消 90已退回
-- -------------------------------------------------------------

-- 12.1 待审核
INSERT INTO `maintenance_order`
(`id`, `order_no`, `title`, `fault_type_id`, `fault_desc`, `building_id`, `floor_id`, `room_id`, `device_id`, `priority`, `status`, `source`, `reporter_id`, `reporter_name`, `reporter_phone`, `expect_time`, `create_time`) VALUES
(1, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 1 DAY), '%Y%m%d'), LPAD(1, 3, '0')),
 'A栋3楼研发二部大范围断网', 1, '整个 3 层办公区无法访问内网和互联网，交换机指示灯异常闪烁，已尝试重启本地网络无效。',
 1, 3, 3, 13, 1, 10, 1, 4, '王芳', '13800000004', DATE_ADD(NOW(), INTERVAL 4 HOUR), DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(2, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 1 DAY), '%Y%m%d'), LPAD(2, 3, '0')),
 'B栋2层会议室 WiFi 频繁掉线', 5, '202 会议室开会期间无线反复断开，视频会议无法正常进行。',
 2, 8, 5, 26, 2, 10, 1, 7, '赵敏', '13800000007', DATE_ADD(NOW(), INTERVAL 8 HOUR), DATE_SUB(NOW(), INTERVAL 16 HOUR)),
(3, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 2 DAY), '%Y%m%d'), LPAD(3, 3, '0')),
 'C栋1层大厅无线 AP 无信号', 2, '大厅区域搜索不到园区 WiFi，展示区平板无法联网。',
 3, 12, 6, 34, 2, 10, 1, 8, '孙磊', '13800000008', DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
(4, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 2 DAY), '%Y%m%d'), LPAD(4, 3, '0')),
 'A栋5层访问外网缓慢', 3, '打开外部网站需要十几秒，内网系统正常，影响产品部日常工作。',
 1, 5, NULL, 1, 3, 10, 1, 4, '王芳', '13800000004', DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY));

-- 12.2 待派单（已审核通过）
INSERT INTO `maintenance_order`
(`id`, `order_no`, `title`, `fault_type_id`, `fault_desc`, `building_id`, `floor_id`, `room_id`, `device_id`, `priority`, `status`, `source`, `reporter_id`, `reporter_name`, `reporter_phone`, `audit_user_id`, `audit_time`, `audit_remark`, `expect_time`, `create_time`) VALUES
(5, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 3 DAY), '%Y%m%d'), LPAD(5, 3, '0')),
 'A栋2层201会议室无法连接 WiFi', 5, '会议室内信号只有一格，连接后无法获取 IP 地址。',
 1, 2, 2, 10, 2, 20, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 3 DAY), '情况属实，同意处理', DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
(6, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 3 DAY), '%Y%m%d'), LPAD(6, 3, '0')),
 'B栋3层人事部 IP 地址冲突', 6, '多台电脑提示 IP 地址冲突，网络时通时断。',
 2, 9, NULL, 28, 3, 20, 1, 7, '赵敏', '13800000007', 2, DATE_SUB(NOW(), INTERVAL 2 DAY), '需要排查私接路由器', DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
(7, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 4 DAY), '%Y%m%d'), LPAD(7, 3, '0')),
 'C栋3层托管服务器无法访问', 2, '托管服务器对外服务端口不通，业务方反馈无法连接。',
 3, 14, NULL, 39, 1, 20, 1, 8, '孙磊', '13800000008', 2, DATE_SUB(NOW(), INTERVAL 4 DAY), '优先级高，尽快安排', DATE_ADD(NOW(), INTERVAL 6 HOUR), DATE_SUB(NOW(), INTERVAL 4 DAY));

-- 12.3 待接单（已派单）
INSERT INTO `maintenance_order`
(`id`, `order_no`, `title`, `fault_type_id`, `fault_desc`, `building_id`, `floor_id`, `room_id`, `device_id`, `priority`, `status`, `source`, `reporter_id`, `reporter_name`, `reporter_phone`, `audit_user_id`, `audit_time`, `audit_remark`, `dispatch_user_id`, `dispatch_time`, `engineer_id`, `engineer_name`, `expect_time`, `create_time`) VALUES
(8, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 5 DAY), '%Y%m%d'), LPAD(8, 3, '0')),
 'A栋2层东区 AP 离线', 2, 'A栋2层东区无法连接无线网络，AP 指示灯熄灭。',
 1, 2, 2, 12, 2, 30, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 5 DAY), '疑似 PoE 供电问题',
 2, DATE_SUB(NOW(), INTERVAL 4 DAY), 3, '李明', DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY)),
(9, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 5 DAY), '%Y%m%d'), LPAD(9, 3, '0')),
 'B栋2层弱电间交换机端口异常', 7, '接入交换机第 12 端口频繁 up/down，导致 2 台办公电脑掉线。',
 2, 8, 5, 25, 3, 30, 1, 7, '赵敏', '13800000007', 2, DATE_SUB(NOW(), INTERVAL 5 DAY), '检查端口与网线',
 2, DATE_SUB(NOW(), INTERVAL 4 DAY), 5, '陈强', DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY)),
(10, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 6 DAY), '%Y%m%d'), LPAD(10, 3, '0')),
 'C栋3层托管机房温度过高', 8, '机房温控告警，环境温度 31℃，已超过阈值 28℃。',
 3, 14, NULL, 38, 2, 30, 3, 8, '孙磊', '13800000008', 2, DATE_SUB(NOW(), INTERVAL 6 DAY), '巡检发现，需现场确认空调',
 2, DATE_SUB(NOW(), INTERVAL 6 DAY), 6, '刘伟', DATE_ADD(NOW(), INTERVAL 12 HOUR), DATE_SUB(NOW(), INTERVAL 6 DAY));

-- 12.4 处理中
INSERT INTO `maintenance_order`
(`id`, `order_no`, `title`, `fault_type_id`, `fault_desc`, `building_id`, `floor_id`, `room_id`, `device_id`, `priority`, `status`, `source`, `reporter_id`, `reporter_name`, `reporter_phone`, `audit_user_id`, `audit_time`, `audit_remark`, `dispatch_user_id`, `dispatch_time`, `engineer_id`, `engineer_name`, `accept_time`, `expect_time`, `create_time`) VALUES
(11, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 6 DAY), '%Y%m%d'), LPAD(11, 3, '0')),
 'A栋核心机房防火墙备机离线', 2, '双机热备切换测试发现备机心跳中断，备机管理口无法 ping 通。',
 1, 1, 1, 4, 1, 40, 3, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 6 DAY), '影响出口可靠性，立即处理',
 2, DATE_SUB(NOW(), INTERVAL 6 DAY), 3, '李明', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(NOW(), INTERVAL 8 HOUR), DATE_SUB(NOW(), INTERVAL 6 DAY)),
(12, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 7 DAY), '%Y%m%d'), LPAD(12, 3, '0')),
 'A栋4层实验室网络时断时续', 1, '实验室多台测试机间歇性断网，每次持续十几秒后恢复。',
 1, 4, NULL, 17, 2, 40, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 7 DAY), '排查环路或广播风暴',
 2, DATE_SUB(NOW(), INTERVAL 7 DAY), 3, '李明', DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY)),
(13, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 7 DAY), '%Y%m%d'), LPAD(13, 3, '0')),
 'B栋4层法务部无法访问内网系统', 4, '能上外网但打不开 OA 与合同系统，其他楼层正常。',
 2, 10, NULL, 31, 3, 40, 1, 7, '赵敏', '13800000007', 2, DATE_SUB(NOW(), INTERVAL 7 DAY), '检查 VLAN 与 ACL',
 2, DATE_SUB(NOW(), INTERVAL 6 DAY), 5, '陈强', DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY)),
(14, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 8 DAY), '%Y%m%d'), LPAD(14, 3, '0')),
 'A栋3层301会议室 AP 信号弱', 5, '会议室内无线信号只有两格，投屏经常卡顿。',
 1, 3, 3, 16, 3, 40, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 8 DAY), '评估增加 AP',
 2, DATE_SUB(NOW(), INTERVAL 7 DAY), 3, '李明', DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 8 DAY)),
(15, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 8 DAY), '%Y%m%d'), LPAD(15, 3, '0')),
 'C栋1层配线间交换机端口损坏', 7, '第 8 端口物理损坏，插入网线无链路，影响大厅自助终端。',
 3, 12, 6, 33, 2, 40, 1, 8, '孙磊', '13800000008', 2, DATE_SUB(NOW(), INTERVAL 8 DAY), '更换端口模块',
 2, DATE_SUB(NOW(), INTERVAL 8 DAY), 6, '刘伟', DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 8 DAY));

-- 12.5 待验收（工程师已提交完成）
INSERT INTO `maintenance_order`
(`id`, `order_no`, `title`, `fault_type_id`, `fault_desc`, `building_id`, `floor_id`, `room_id`, `device_id`, `priority`, `status`, `source`, `reporter_id`, `reporter_name`, `reporter_phone`, `audit_user_id`, `audit_time`, `audit_remark`, `dispatch_user_id`, `dispatch_time`, `engineer_id`, `engineer_name`, `accept_time`, `finish_time`, `finish_desc`, `expect_time`, `create_time`) VALUES
(16, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 9 DAY), '%Y%m%d'), LPAD(16, 3, '0')),
 'A栋2层研发一部网速慢', 3, '研发一部访问代码仓库速度很慢，克隆项目经常超时。',
 1, 2, 2, 9, 3, 50, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 9 DAY), '检查上联带宽',
 2, DATE_SUB(NOW(), INTERVAL 9 DAY), 3, '李明', DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY),
 '检查发现上联端口协商为百兆，已改为千兆全双工，测速恢复正常。', DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 9 DAY)),
(17, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 9 DAY), '%Y%m%d'), LPAD(17, 3, '0')),
 'B栋2层办公区无线频繁掉线', 5, '办公区无线每隔几分钟断开重连，影响日常办公。',
 2, 8, 5, 27, 3, 50, 1, 7, '赵敏', '13800000007', 2, DATE_SUB(NOW(), INTERVAL 9 DAY), '检查 AP 负载',
 2, DATE_SUB(NOW(), INTERVAL 8 DAY), 5, '陈强', DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY),
 'AP 信道与邻楼冲突，已调整为 5G 优先并固定信道 149，观察两天稳定。', DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 9 DAY)),
(18, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 10 DAY), '%Y%m%d'), LPAD(18, 3, '0')),
 'A栋业务服务器磁盘告警', 7, '服务器系统盘使用率 96%，应用写入失败。',
 1, 1, 1, 6, 2, 50, 3, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 10 DAY), '需要清理或扩容',
 2, DATE_SUB(NOW(), INTERVAL 10 DAY), 6, '刘伟', DATE_SUB(NOW(), INTERVAL 9 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY),
 '清理历史日志 42GB，并将日志目录迁移至数据盘，当前使用率 61%。', DATE_ADD(NOW(), INTERVAL 12 HOUR), DATE_SUB(NOW(), INTERVAL 10 DAY)),
(19, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 10 DAY), '%Y%m%d'), LPAD(19, 3, '0')),
 'C栋2层会议室网络不通', 1, '会议室内网口全部无法上网，无线正常。',
 3, 13, NULL, 36, 2, 50, 1, 8, '孙磊', '13800000008', 2, DATE_SUB(NOW(), INTERVAL 10 DAY), '检查接入交换机',
 2, DATE_SUB(NOW(), INTERVAL 9 DAY), 6, '刘伟', DATE_SUB(NOW(), INTERVAL 9 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY),
 '接入交换机上联光模块松动，重新插拔并清洁光纤端面后恢复。', DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY));

-- 12.6 已完成（用户已验收）
INSERT INTO `maintenance_order`
(`id`, `order_no`, `title`, `fault_type_id`, `fault_desc`, `building_id`, `floor_id`, `room_id`, `device_id`, `priority`, `status`, `source`, `reporter_id`, `reporter_name`, `reporter_phone`, `audit_user_id`, `audit_time`, `audit_remark`, `dispatch_user_id`, `dispatch_time`, `engineer_id`, `engineer_name`, `accept_time`, `finish_time`, `finish_desc`, `verify_time`, `verify_remark`, `evaluated`, `create_time`) VALUES
(20, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 288 HOUR), '%Y%m%d'), LPAD(20, 3, '0')),
 'A栋6层会议室新装网络不通', 1, '新装修会议室墙面网口全部不通，装修施工后未做链路测试。',
 1, 6, NULL, NULL, 3, 60, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 286 HOUR), '安排弱电测试',
 2, DATE_SUB(NOW(), INTERVAL 284 HOUR), 3, '李明', DATE_SUB(NOW(), INTERVAL 283 HOUR),
 DATE_SUB(NOW(), INTERVAL 264 HOUR), '机房配线架跳线未打，已按标签补打并测试全部 8 个点位通过。',
 DATE_SUB(NOW(), INTERVAL 260 HOUR), '已现场测试，可以正常使用，感谢。', 1, DATE_SUB(NOW(), INTERVAL 288 HOUR)),
(21, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 312 HOUR), '%Y%m%d'), LPAD(21, 3, '0')),
 'B栋3层财务部打印机无法联网', 4, '财务部网络打印机无法连接，其他电脑上网正常。',
 2, 9, NULL, 28, 3, 60, 1, 7, '赵敏', '13800000007', 2, DATE_SUB(NOW(), INTERVAL 310 HOUR), '检查终端与交换机端口',
 2, DATE_SUB(NOW(), INTERVAL 308 HOUR), 5, '陈强', DATE_SUB(NOW(), INTERVAL 307 HOUR),
 DATE_SUB(NOW(), INTERVAL 288 HOUR), '交换机端口被误配置到隔离 VLAN，已恢复至办公 VLAN 并保存配置。',
 DATE_SUB(NOW(), INTERVAL 284 HOUR), '打印恢复正常。', 1, DATE_SUB(NOW(), INTERVAL 312 HOUR)),
(22, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 336 HOUR), '%Y%m%d'), LPAD(22, 3, '0')),
 'A栋5层产品部无线频繁掉线', 5, '产品部同事反馈无线每隔十几分钟断开一次。',
 1, 5, NULL, 21, 3, 60, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 334 HOUR), '检查 AP 与信道',
 2, DATE_SUB(NOW(), INTERVAL 332 HOUR), 3, '李明', DATE_SUB(NOW(), INTERVAL 331 HOUR),
 DATE_SUB(NOW(), INTERVAL 312 HOUR), 'AP 固件版本过旧导致漫游异常，升级至 3.0.8 并优化功率后稳定。',
 DATE_SUB(NOW(), INTERVAL 308 HOUR), '已观察一天，不再掉线。', 1, DATE_SUB(NOW(), INTERVAL 336 HOUR)),
(23, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 360 HOUR), '%Y%m%d'), LPAD(23, 3, '0')),
 'C栋1层展示大厅网络中断', 1, '展示大厅所有终端无法联网，大屏内容无法更新。',
 3, 12, 6, 34, 2, 60, 1, 8, '孙磊', '13800000008', 2, DATE_SUB(NOW(), INTERVAL 358 HOUR), '优先恢复展示',
 2, DATE_SUB(NOW(), INTERVAL 356 HOUR), 6, '刘伟', DATE_SUB(NOW(), INTERVAL 355 HOUR),
 DATE_SUB(NOW(), INTERVAL 336 HOUR), '配线间上联光纤被施工压断，重新熔接 4 芯并测试衰减正常。',
 DATE_SUB(NOW(), INTERVAL 332 HOUR), '大屏已恢复，处理及时。', 1, DATE_SUB(NOW(), INTERVAL 360 HOUR)),
(24, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 384 HOUR), '%Y%m%d'), LPAD(24, 3, '0')),
 'A栋2层接入交换机端口故障', 7, '2 层东区第 20 端口无法使用，连接电脑无链路。',
 1, 2, 2, 9, 2, 60, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 382 HOUR), '更换端口或模块',
 2, DATE_SUB(NOW(), INTERVAL 380 HOUR), 3, '李明', DATE_SUB(NOW(), INTERVAL 379 HOUR),
 DATE_SUB(NOW(), INTERVAL 360 HOUR), '端口防雷模块击穿，更换模块并将业务迁移至备用端口。',
 DATE_SUB(NOW(), INTERVAL 356 HOUR), '端口恢复正常。', 1, DATE_SUB(NOW(), INTERVAL 384 HOUR)),
(25, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 408 HOUR), '%Y%m%d'), LPAD(25, 3, '0')),
 'B栋5层培训室 WiFi 信号弱', 5, '培训室可容纳 40 人，现有 AP 覆盖不足，后排经常断连。',
 2, 11, NULL, NULL, 3, 60, 1, 7, '赵敏', '13800000007', 2, DATE_SUB(NOW(), INTERVAL 406 HOUR), '评估增加 AP',
 2, DATE_SUB(NOW(), INTERVAL 404 HOUR), 5, '陈强', DATE_SUB(NOW(), INTERVAL 403 HOUR),
 DATE_SUB(NOW(), INTERVAL 384 HOUR), '新增 1 台吸顶 AP 并调整信道规划，覆盖强度达标。',
 DATE_SUB(NOW(), INTERVAL 380 HOUR), '培训期间测试正常。', 1, DATE_SUB(NOW(), INTERVAL 408 HOUR)),
(26, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 432 HOUR), '%Y%m%d'), LPAD(26, 3, '0')),
 'A栋数据库服务器连接数异常', 2, '业务系统提示数据库连接池耗尽，响应超时。',
 1, 1, 1, 7, 2, 60, 3, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 430 HOUR), '排查慢查询',
 2, DATE_SUB(NOW(), INTERVAL 428 HOUR), 6, '刘伟', DATE_SUB(NOW(), INTERVAL 427 HOUR),
 DATE_SUB(NOW(), INTERVAL 408 HOUR), '定位到未关闭连接的定时任务，已修复并增加连接数监控。',
 DATE_SUB(NOW(), INTERVAL 404 HOUR), '业务恢复正常。', 1, DATE_SUB(NOW(), INTERVAL 432 HOUR)),
(27, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 456 HOUR), '%Y%m%d'), LPAD(27, 3, '0')),
 'C栋3层托管机房 UPS 告警', 7, 'UPS 电池组告警，市电正常但电池容量不足。',
 3, 14, NULL, 40, 2, 60, 3, 8, '孙磊', '13800000008', 2, DATE_SUB(NOW(), INTERVAL 454 HOUR), '联系厂商更换电池',
 2, DATE_SUB(NOW(), INTERVAL 452 HOUR), 6, '刘伟', DATE_SUB(NOW(), INTERVAL 451 HOUR),
 DATE_SUB(NOW(), INTERVAL 432 HOUR), '更换 12 节电池组并完成放电测试，续航恢复至 45 分钟。',
 DATE_SUB(NOW(), INTERVAL 428 HOUR), '已确认电池更换完成。', 1, DATE_SUB(NOW(), INTERVAL 456 HOUR)),
(28, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 480 HOUR), '%Y%m%d'), LPAD(28, 3, '0')),
 'A栋4层测试机无法获取 IP', 6, '实验室 3 台测试机获取到 169.254 网段地址，无法上网。',
 1, 4, NULL, 17, 3, 60, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 478 HOUR), '检查 DHCP 与私接设备',
 2, DATE_SUB(NOW(), INTERVAL 476 HOUR), 3, '李明', DATE_SUB(NOW(), INTERVAL 475 HOUR),
 DATE_SUB(NOW(), INTERVAL 456 HOUR), '发现实验区私接路由器开启 DHCP，已关闭并纳入准入管理。',
 DATE_SUB(NOW(), INTERVAL 452 HOUR), '问题解决。', 1, DATE_SUB(NOW(), INTERVAL 480 HOUR)),
(29, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 504 HOUR), '%Y%m%d'), LPAD(29, 3, '0')),
 'B栋1层大厅无线覆盖不足', 5, '一楼大厅与接待区信号弱，访客无法连接网络。',
 2, 7, NULL, NULL, 2, 60, 1, 7, '赵敏', '13800000007', 2, DATE_SUB(NOW(), INTERVAL 502 HOUR), '增加覆盖点位',
 2, DATE_SUB(NOW(), INTERVAL 500 HOUR), 5, '陈强', DATE_SUB(NOW(), INTERVAL 499 HOUR),
 DATE_SUB(NOW(), INTERVAL 480 HOUR), '大厅新增 2 台 AP 并启用访客网络隔离，覆盖与安全均达标。',
 DATE_SUB(NOW(), INTERVAL 476 HOUR), '访客网络可正常使用。', 1, DATE_SUB(NOW(), INTERVAL 504 HOUR)),
(30, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 528 HOUR), '%Y%m%d'), LPAD(30, 3, '0')),
 'A栋3层打印机无法联网', 4, '3 层公共打印机离线，多台电脑无法打印。',
 1, 3, 3, 13, 3, 60, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 526 HOUR), '检查交换机端口',
 2, DATE_SUB(NOW(), INTERVAL 524 HOUR), 3, '李明', DATE_SUB(NOW(), INTERVAL 523 HOUR),
 DATE_SUB(NOW(), INTERVAL 504 HOUR), '接入交换机端口老化导致链路不稳定，更换端口后恢复。',
 DATE_SUB(NOW(), INTERVAL 500 HOUR), '打印正常。', 0, DATE_SUB(NOW(), INTERVAL 528 HOUR)),
(31, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 576 HOUR), '%Y%m%d'), LPAD(31, 3, '0')),
 'C栋2层投影无法联网', 4, '会议室投影仪无法连接网络投放云端文档。',
 3, 13, NULL, 37, 3, 60, 1, 8, '孙磊', '13800000008', 2, DATE_SUB(NOW(), INTERVAL 574 HOUR), '检查无线与网口',
 2, DATE_SUB(NOW(), INTERVAL 572 HOUR), 6, '刘伟', DATE_SUB(NOW(), INTERVAL 571 HOUR),
 DATE_SUB(NOW(), INTERVAL 552 HOUR), '投影仪无线网卡驱动异常，升级固件并重新绑定 SSID。',
 DATE_SUB(NOW(), INTERVAL 548 HOUR), '可以正常投屏。', 0, DATE_SUB(NOW(), INTERVAL 576 HOUR)),
(32, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 624 HOUR), '%Y%m%d'), LPAD(32, 3, '0')),
 'A栋2层无线认证失败', 5, '员工反馈连接园区 WiFi 后无法通过认证，反复弹窗。',
 1, 2, 2, 11, 3, 60, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 622 HOUR), '检查认证服务器',
 2, DATE_SUB(NOW(), INTERVAL 620 HOUR), 3, '李明', DATE_SUB(NOW(), INTERVAL 619 HOUR),
 DATE_SUB(NOW(), INTERVAL 600 HOUR), '认证服务器证书过期，更新证书并重启认证服务后恢复。',
 DATE_SUB(NOW(), INTERVAL 596 HOUR), '认证恢复正常。', 0, DATE_SUB(NOW(), INTERVAL 624 HOUR));

-- 12.7 异常状态（已驳回 / 已取消 / 已退回）
INSERT INTO `maintenance_order`
(`id`, `order_no`, `title`, `fault_type_id`, `fault_desc`, `building_id`, `floor_id`, `room_id`, `device_id`, `priority`, `status`, `source`, `reporter_id`, `reporter_name`, `reporter_phone`, `audit_user_id`, `audit_time`, `audit_remark`, `dispatch_user_id`, `dispatch_time`, `engineer_id`, `engineer_name`, `accept_time`, `create_time`) VALUES
(33, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 360 HOUR), '%Y%m%d'), LPAD(33, 3, '0')),
 '网络有问题', 8, '就是上不了网，麻烦看一下。',
 2, 8, NULL, NULL, 4, 70, 1, 7, '赵敏', '13800000007', 2, DATE_SUB(NOW(), INTERVAL 358 HOUR),
 '信息不完整，请补充具体位置、终端数量与故障现象后重新提交', NULL, NULL, NULL, NULL, NULL, DATE_SUB(NOW(), INTERVAL 360 HOUR)),
(34, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 480 HOUR), '%Y%m%d'), LPAD(34, 3, '0')),
 '重复提交：B栋3层网速慢', 3, '和之前提交的工单是同一个问题，再次提交。',
 2, 9, NULL, 28, 4, 70, 1, 7, '赵敏', '13800000007', 2, DATE_SUB(NOW(), INTERVAL 478 HOUR),
 '与工单重复，已合并至原工单处理', NULL, NULL, NULL, NULL, NULL, DATE_SUB(NOW(), INTERVAL 480 HOUR)),
(35, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 240 HOUR), '%Y%m%d'), LPAD(35, 3, '0')),
 'A栋5层临时断网（已恢复）', 1, '上午断网十几分钟，现在已经恢复，先提交一下。',
 1, 5, NULL, 20, 4, 80, 1, 4, '王芳', '13800000004', 2, DATE_SUB(NOW(), INTERVAL 238 HOUR),
 '用户反馈已自行恢复，工单取消', NULL, NULL, NULL, NULL, NULL, DATE_SUB(NOW(), INTERVAL 240 HOUR)),
(36, CONCAT('WO', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 168 HOUR), '%Y%m%d'), LPAD(36, 3, '0')),
 'C栋4层办公室空调不制冷', 8, '办公室空调不制冷，怀疑是网络控制面板故障。',
 3, 15, NULL, NULL, 4, 90, 1, 8, '孙磊', '13800000008', 2, DATE_SUB(NOW(), INTERVAL 166 HOUR),
 '非网络类故障，转后勤部门处理', 2, DATE_SUB(NOW(), INTERVAL 165 HOUR), 6, '刘伟', DATE_SUB(NOW(), INTERVAL 164 HOUR), DATE_SUB(NOW(), INTERVAL 168 HOUR));

-- -------------------------------------------------------------
-- 13. 派单记录（由工单表派生，保证一致性）
-- -------------------------------------------------------------
INSERT INTO `order_dispatch`
(`order_id`, `dispatcher_id`, `dispatcher_name`, `engineer_id`, `engineer_name`, `dispatch_type`, `dispatch_remark`, `accept_status`, `accept_time`, `create_time`)
SELECT `id`, 2, '张建国', `engineer_id`, `engineer_name`, 1,
       CONCAT('请尽快处理，故障等级：', CASE `priority` WHEN 1 THEN '紧急' WHEN 2 THEN '高' WHEN 3 THEN '普通' ELSE '低' END),
       CASE WHEN `accept_time` IS NOT NULL THEN 1 ELSE 0 END,
       `accept_time`, `dispatch_time`
FROM `maintenance_order`
WHERE `engineer_id` IS NOT NULL AND `dispatch_time` IS NOT NULL;

-- -------------------------------------------------------------
-- 14. 工单流转记录（由工单表派生）
-- -------------------------------------------------------------
-- 14.1 提交
INSERT INTO `order_process` (`order_id`, `process_type`, `operator_id`, `operator_name`, `operator_role`, `content`, `new_status`, `create_time`)
SELECT `id`, 1, `reporter_id`, `reporter_name`, 'USER', '提交故障报修工单', 10, `create_time`
FROM `maintenance_order`;

-- 14.2 审核通过
INSERT INTO `order_process` (`order_id`, `process_type`, `operator_id`, `operator_name`, `operator_role`, `content`, `old_status`, `new_status`, `create_time`)
SELECT `id`, 2, `audit_user_id`, '张建国', 'MANAGER',
       CONCAT('审核通过。', IFNULL(`audit_remark`, '')), 10, 20, `audit_time`
FROM `maintenance_order`
WHERE `audit_user_id` IS NOT NULL AND `status` <> 70;

-- 14.3 驳回
INSERT INTO `order_process` (`order_id`, `process_type`, `operator_id`, `operator_name`, `operator_role`, `content`, `old_status`, `new_status`, `create_time`)
SELECT `id`, 3, `audit_user_id`, '张建国', 'MANAGER',
       CONCAT('审核驳回：', IFNULL(`audit_remark`, '')), 10, 70, `audit_time`
FROM `maintenance_order`
WHERE `status` = 70;

-- 14.4 派单
INSERT INTO `order_process` (`order_id`, `process_type`, `operator_id`, `operator_name`, `operator_role`, `content`, `old_status`, `new_status`, `create_time`)
SELECT `id`, 4, `dispatch_user_id`, '张建国', 'MANAGER',
       CONCAT('派单给工程师 ', `engineer_name`), 20, 30, `dispatch_time`
FROM `maintenance_order`
WHERE `dispatch_time` IS NOT NULL AND `status` NOT IN (90);

-- 14.5 接单
INSERT INTO `order_process` (`order_id`, `process_type`, `operator_id`, `operator_name`, `operator_role`, `content`, `old_status`, `new_status`, `create_time`)
SELECT `id`, 5, `engineer_id`, `engineer_name`, 'ENGINEER', '工程师已接单，准备前往现场处理', 30, 40, `accept_time`
FROM `maintenance_order`
WHERE `accept_time` IS NOT NULL AND `status` NOT IN (90);

-- 14.6 维修完成
INSERT INTO `order_process` (`order_id`, `process_type`, `operator_id`, `operator_name`, `operator_role`, `content`, `old_status`, `new_status`, `create_time`)
SELECT `id`, 7, `engineer_id`, `engineer_name`, 'ENGINEER', IFNULL(`finish_desc`, '故障已处理完成'), 40, 50, `finish_time`
FROM `maintenance_order`
WHERE `finish_time` IS NOT NULL;

-- 14.7 用户验收
INSERT INTO `order_process` (`order_id`, `process_type`, `operator_id`, `operator_name`, `operator_role`, `content`, `old_status`, `new_status`, `create_time`)
SELECT `id`, 8, `reporter_id`, `reporter_name`, 'USER',
       CONCAT('验收通过。', IFNULL(`verify_remark`, '')), 50, 60, `verify_time`
FROM `maintenance_order`
WHERE `verify_time` IS NOT NULL;

-- 14.8 取消（用户主动取消）
INSERT INTO `order_process` (`order_id`, `process_type`, `operator_id`, `operator_name`, `operator_role`, `content`, `old_status`, `new_status`, `create_time`)
SELECT `id`, 11, `reporter_id`, `reporter_name`, 'USER', '故障已自行恢复，申请取消工单', 10, 80,
       DATE_ADD(`create_time`, INTERVAL 40 MINUTE)
FROM `maintenance_order` WHERE `status` = 80;

-- 14.9 退回（工程师反馈非本专业范围）
INSERT INTO `order_process` (`order_id`, `process_type`, `operator_id`, `operator_name`, `operator_role`, `content`, `old_status`, `new_status`, `create_time`)
SELECT `id`, 10, `engineer_id`, `engineer_name`, 'ENGINEER', '现场确认为空调设备故障，非网络问题，退回并转后勤处理', 40, 90,
       DATE_ADD(`accept_time`, INTERVAL 30 MINUTE)
FROM `maintenance_order` WHERE `status` = 90;

-- -------------------------------------------------------------
-- 15. 工单评价（已完成工单中的 10 条）
-- -------------------------------------------------------------
INSERT INTO `order_evaluation`
(`order_id`, `user_id`, `user_name`, `score`, `attitude_score`, `speed_score`, `quality_score`, `content`, `create_time`) VALUES
(20, 4, '王芳', 5, 5, 4, 5, '师傅上门很快，跳线打得很规范，还帮忙测试了全部点位。', DATE_SUB(NOW(), INTERVAL 258 HOUR)),
(21, 7, '赵敏', 5, 5, 5, 5, '十几分钟就解决了，效率很高。', DATE_SUB(NOW(), INTERVAL 282 HOUR)),
(22, 4, '王芳', 4, 4, 4, 5, '升级固件后确实稳定了，就是等待配件用了一天。', DATE_SUB(NOW(), INTERVAL 306 HOUR)),
(23, 8, '孙磊', 5, 5, 5, 4, '光纤熔接很专业，展示活动没受影响。', DATE_SUB(NOW(), INTERVAL 330 HOUR)),
(24, 4, '王芳', 5, 4, 5, 5, '端口更换及时，还预留了备用端口。', DATE_SUB(NOW(), INTERVAL 354 HOUR)),
(25, 7, '赵敏', 4, 5, 4, 4, '新增 AP 后覆盖明显改善，建议以后会议室都按这个标准。', DATE_SUB(NOW(), INTERVAL 378 HOUR)),
(26, 4, '王芳', 5, 5, 4, 5, '定位到了根因，不是简单重启，很负责。', DATE_SUB(NOW(), INTERVAL 402 HOUR)),
(27, 8, '孙磊', 5, 4, 4, 5, 'UPS 电池更换完成，机房供电更放心了。', DATE_SUB(NOW(), INTERVAL 426 HOUR)),
(28, 4, '王芳', 4, 4, 4, 4, '找到了私接路由器，问题解决。', DATE_SUB(NOW(), INTERVAL 450 HOUR)),
(29, 7, '赵敏', 5, 5, 5, 4, '大厅访客网络好用了，接待工作方便很多。', DATE_SUB(NOW(), INTERVAL 474 HOUR));

-- -------------------------------------------------------------
-- 16. 设备告警（24 条）
-- 类型：1设备离线 2CPU异常 3端口异常 4网络中断 5流量异常 6硬件故障
-- 等级：1严重 2重要 3一般 4提示
-- 状态：0未处理 1处理中 2已处理 3已忽略
-- -------------------------------------------------------------
INSERT INTO `device_alarm`
(`alarm_no`, `device_id`, `device_name`, `alarm_type`, `alarm_level`, `alarm_title`, `alarm_content`, `alarm_time`, `status`, `handler_id`, `handler_name`, `handle_time`, `handle_remark`, `order_id`, `create_time`) VALUES
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '001'), 4,  '园区出口防火墙-02', 1, 1, '出口防火墙备机离线', 'FW-02 心跳中断，双机热备降级为单机运行，需立即排查。', DATE_SUB(NOW(), INTERVAL 2 HOUR), 0, NULL, NULL, NULL, NULL, 11, DATE_SUB(NOW(), INTERVAL 2 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '002'), 13, 'A栋3层接入交换机', 1, 1, 'A栋3层接入交换机离线', '设备连续 5 次 ICMP 探测失败，端口全部中断。', DATE_SUB(NOW(), INTERVAL 20 HOUR), 0, NULL, NULL, NULL, NULL, 1, DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '003'), 12, 'A栋2层AP-会议室', 1, 3, '无线 AP 离线', 'AP-A-F2-03 离线，覆盖区域无线中断。', DATE_SUB(NOW(), INTERVAL 30 HOUR), 0, NULL, NULL, NULL, NULL, 8, DATE_SUB(NOW(), INTERVAL 30 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '004'), 26, 'B栋2层AP-会议室', 5, 2, 'AP 频繁上下线', '检测到 AP 在 1 小时内重连 18 次，疑似供电或信道干扰。', DATE_SUB(NOW(), INTERVAL 25 HOUR), 1, 5, '陈强', DATE_SUB(NOW(), INTERVAL 20 HOUR), '已到现场确认，等待备件更换', 2, DATE_SUB(NOW(), INTERVAL 25 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '005'), 33, 'C栋1层接入交换机', 3, 2, '交换机端口物理层异常', '端口 Gi0/8 检测到链路震荡，CRC 错包持续增长。', DATE_SUB(NOW(), INTERVAL 40 HOUR), 1, 6, '刘伟', DATE_SUB(NOW(), INTERVAL 36 HOUR), '更换端口模块中', 15, DATE_SUB(NOW(), INTERVAL 40 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '006'), 38, 'C栋3层接入交换机', 6, 2, '机房环境温度超阈值', 'C栋3层托管机房温度 31℃，超过阈值 28℃。', DATE_SUB(NOW(), INTERVAL 26 HOUR), 1, 6, '刘伟', DATE_SUB(NOW(), INTERVAL 24 HOUR), '已联系空调维保', 10, DATE_SUB(NOW(), INTERVAL 26 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '007'), 9,  'A栋2层接入交换机', 3, 3, '交换机端口频繁 up/down', '端口 Gi0/20 在 10 分钟内状态切换 6 次。', DATE_SUB(NOW(), INTERVAL 100 HOUR), 2, 3, '李明', DATE_SUB(NOW(), INTERVAL 96 HOUR), '更换防雷模块后恢复', NULL, DATE_SUB(NOW(), INTERVAL 100 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '008'), 17, 'A栋4层接入交换机', 4, 1, 'A栋4层网络间歇中断', '检测到广播风暴，端口流量突增 300Mbps。', DATE_SUB(NOW(), INTERVAL 150 HOUR), 2, 3, '李明', DATE_SUB(NOW(), INTERVAL 144 HOUR), '定位私接路由器，已关闭端口', 12, DATE_SUB(NOW(), INTERVAL 150 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '009'), 31, 'B栋4层接入交换机', 4, 2, 'B栋4层丢包率异常', '出口丢包率 12%，高于阈值 5%。', DATE_SUB(NOW(), INTERVAL 160 HOUR), 2, 5, '陈强', DATE_SUB(NOW(), INTERVAL 154 HOUR), 'VLAN 配置错误已修正', 13, DATE_SUB(NOW(), INTERVAL 160 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '010'), 16, 'A栋3层AP-会议室', 5, 3, '无线信号强度不足', '301 会议室 RSSI 低至 -78dBm。', DATE_SUB(NOW(), INTERVAL 190 HOUR), 2, 3, '李明', DATE_SUB(NOW(), INTERVAL 186 HOUR), '调整功率并评估加装 AP', 14, DATE_SUB(NOW(), INTERVAL 190 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '011'), 34, 'C栋1层AP-大厅', 1, 3, '无线 AP 离线', 'AP-C-F1-01 离线，大厅无线中断。', DATE_SUB(NOW(), INTERVAL 200 HOUR), 2, 6, '刘伟', DATE_SUB(NOW(), INTERVAL 196 HOUR), '上联光纤熔接完成恢复', 23, DATE_SUB(NOW(), INTERVAL 200 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '012'), 21, 'A栋5层AP-东区', 5, 3, 'AP 漫游异常', '终端在 AP 之间频繁切换，单次连接不足 2 分钟。', DATE_SUB(NOW(), INTERVAL 210 HOUR), 2, 3, '李明', DATE_SUB(NOW(), INTERVAL 206 HOUR), '升级固件后正常', 22, DATE_SUB(NOW(), INTERVAL 210 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '013'), 39, '托管服务器-01', 3, 2, '服务器业务端口不通', '对外服务端口 8080 探测失败。', DATE_SUB(NOW(), INTERVAL 220 HOUR), 2, 6, '刘伟', DATE_SUB(NOW(), INTERVAL 214 HOUR), '安全策略误拦截，已放行', NULL, DATE_SUB(NOW(), INTERVAL 220 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '014'), 6,  '业务应用服务器-01', 6, 2, '服务器磁盘使用率过高', '系统盘使用率 96%，超过阈值 90%。', DATE_SUB(NOW(), INTERVAL 240 HOUR), 2, 6, '刘伟', DATE_SUB(NOW(), INTERVAL 236 HOUR), '清理日志并迁移目录', 18, DATE_SUB(NOW(), INTERVAL 240 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '015'), 40, '托管服务器-02', 6, 2, 'UPS 电池容量不足', 'UPS 自检报告电池组容量低于 40%。', DATE_SUB(NOW(), INTERVAL 250 HOUR), 2, 6, '刘伟', DATE_SUB(NOW(), INTERVAL 246 HOUR), '更换电池组完成', 27, DATE_SUB(NOW(), INTERVAL 250 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '016'), 7,  '数据库服务器-01', 2, 2, '数据库连接数接近上限', '当前连接数 480/500，存在连接泄漏风险。', DATE_SUB(NOW(), INTERVAL 260 HOUR), 2, 6, '刘伟', DATE_SUB(NOW(), INTERVAL 256 HOUR), '修复定时任务连接泄漏', 26, DATE_SUB(NOW(), INTERVAL 260 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '017'), 28, 'B栋3层接入交换机', 4, 3, '检测到 IP 地址冲突', '同一 IP 出现两个 MAC 地址响应。', DATE_SUB(NOW(), INTERVAL 270 HOUR), 2, 5, '陈强', DATE_SUB(NOW(), INTERVAL 266 HOUR), '关闭私接 DHCP 设备', NULL, DATE_SUB(NOW(), INTERVAL 270 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '018'), 35, 'C栋1层AP-展示区', 1, 4, 'AP 短时离线后恢复', '离线约 3 分钟后自动恢复，无需处理。', DATE_SUB(NOW(), INTERVAL 280 HOUR), 3, 2, '张建国', DATE_SUB(NOW(), INTERVAL 279 HOUR), '瞬时抖动，已忽略', NULL, DATE_SUB(NOW(), INTERVAL 280 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '019'), 22, 'A栋5层AP-西区', 5, 4, '无线终端数突增', '连接数由 12 增至 46，超出设计容量。', DATE_SUB(NOW(), INTERVAL 290 HOUR), 3, 2, '张建国', DATE_SUB(NOW(), INTERVAL 289 HOUR), '临时会议导致，已恢复', NULL, DATE_SUB(NOW(), INTERVAL 290 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '020'), 37, 'C栋2层AP-会议室', 5, 4, '无线认证失败率升高', '5 分钟内认证失败 23 次。', DATE_SUB(NOW(), INTERVAL 300 HOUR), 3, 2, '张建国', DATE_SUB(NOW(), INTERVAL 299 HOUR), '终端密码错误，非设备问题', NULL, DATE_SUB(NOW(), INTERVAL 300 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '021'), 1,  'A栋核心交换机-01', 2, 3, '核心交换机 CPU 使用率偏高', 'CPU 5 分钟均值 68%，峰值 82%。', DATE_SUB(NOW(), INTERVAL 310 HOUR), 2, 3, '李明', DATE_SUB(NOW(), INTERVAL 306 HOUR), '优化 ACL 后回落至 40%', NULL, DATE_SUB(NOW(), INTERVAL 310 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '022'), 2,  'A栋核心交换机-02', 6, 3, '风扇模块转速异常', '风扇 3 转速低于阈值，温度正常。', DATE_SUB(NOW(), INTERVAL 320 HOUR), 2, 6, '刘伟', DATE_SUB(NOW(), INTERVAL 316 HOUR), '更换风扇模块', NULL, DATE_SUB(NOW(), INTERVAL 320 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '023'), 5,  'A栋出口路由器', 3, 2, '光模块收光功率偏低', '收光 -23dBm，接近告警阈值 -24dBm。', DATE_SUB(NOW(), INTERVAL 330 HOUR), 2, 5, '陈强', DATE_SUB(NOW(), INTERVAL 326 HOUR), '清洁光纤端面后恢复至 -19dBm', NULL, DATE_SUB(NOW(), INTERVAL 330 HOUR)),
(CONCAT('AL', DATE_FORMAT(NOW(), '%Y%m%d'), '024'), 25, 'B栋2层接入交换机', 3, 3, '端口错包率超阈值', '端口 Gi0/12 CRC 错包 1.2%。', DATE_SUB(NOW(), INTERVAL 340 HOUR), 2, 5, '陈强', DATE_SUB(NOW(), INTERVAL 336 HOUR), '更换网线水晶头', 9, DATE_SUB(NOW(), INTERVAL 340 HOUR));

-- -------------------------------------------------------------
-- 17. 操作日志（30 条）
-- -------------------------------------------------------------
INSERT INTO `operation_log`
(`user_id`, `username`, `real_name`, `module`, `operation`, `request_method`, `request_url`, `request_param`, `ip`, `status`, `cost_time`, `create_time`) VALUES
(1, 'admin',    '系统管理员', '用户管理', '新增用户 user3', 'POST', '/api/system/user', '{"username":"user3","realName":"孙磊"}', '192.168.1.21', 1, 86,  DATE_SUB(NOW(), INTERVAL 200 HOUR)),
(1, 'admin',    '系统管理员', '角色管理', '修改角色权限：园区管理员', 'PUT', '/api/system/role/2/permission', '{"permissionIds":[1,2,10,11]}', '192.168.1.21', 1, 64, DATE_SUB(NOW(), INTERVAL 199 HOUR)),
(2, 'manager',  '张建国',     '网络设备', '新增设备 SW-A-F5-01', 'POST', '/api/device', '{"deviceCode":"SW-A-F5-01"}', '192.168.1.35', 1, 92, DATE_SUB(NOW(), INTERVAL 190 HOUR)),
(2, 'manager',  '张建国',     '网络设备', '编辑设备 AP-A-F2-03', 'PUT', '/api/device/12', '{"status":0}', '192.168.1.35', 1, 71, DATE_SUB(NOW(), INTERVAL 188 HOUR)),
(2, 'manager',  '张建国',     '工单管理', '审核通过工单 WO-001', 'POST', '/api/order/audit', '{"orderId":5,"pass":true}', '192.168.1.35', 1, 58, DATE_SUB(NOW(), INTERVAL 186 HOUR)),
(2, 'manager',  '张建国',     '工单管理', '派单给李明', 'POST', '/api/order/dispatch', '{"orderId":8,"engineerId":3}', '192.168.1.35', 1, 63, DATE_SUB(NOW(), INTERVAL 184 HOUR)),
(3, 'engineer', '李明',       '工单管理', '接单 WO-008', 'POST', '/api/order/accept', '{"orderId":8}', '192.168.1.41', 1, 45, DATE_SUB(NOW(), INTERVAL 182 HOUR)),
(3, 'engineer', '李明',       '工单管理', '提交维修记录', 'POST', '/api/order/finish', '{"orderId":16}', '192.168.1.41', 1, 77, DATE_SUB(NOW(), INTERVAL 180 HOUR)),
(4, 'user',     '王芳',       '工单管理', '提交报修工单', 'POST', '/api/order', '{"title":"A栋3楼大范围断网"}', '192.168.1.62', 1, 118, DATE_SUB(NOW(), INTERVAL 178 HOUR)),
(4, 'user',     '王芳',       '工单管理', '工单验收', 'POST', '/api/order/verify', '{"orderId":16}', '192.168.1.62', 1, 52, DATE_SUB(NOW(), INTERVAL 176 HOUR)),
(4, 'user',     '王芳',       '工单管理', '提交评价', 'POST', '/api/order/evaluate', '{"orderId":16,"score":5}', '192.168.1.62', 1, 49, DATE_SUB(NOW(), INTERVAL 175 HOUR)),
(2, 'manager',  '张建国',     '告警管理', '处理告警 AL-006', 'PUT', '/api/alarm/6/handle', '{"handleRemark":"已联系空调维保"}', '192.168.1.35', 1, 55, DATE_SUB(NOW(), INTERVAL 170 HOUR)),
(6, 'engineer3','刘伟',       '网络设备', '编辑设备 SRV-C-01', 'PUT', '/api/device/39', '{"remark":"已过保"}', '192.168.1.44', 1, 68, DATE_SUB(NOW(), INTERVAL 168 HOUR)),
(1, 'admin',    '系统管理员', '系统配置', '修改系统配置 order.auto.close.hours', 'PUT', '/api/system/config', '{"key":"order.auto.close.hours","value":"72"}', '192.168.1.21', 1, 41, DATE_SUB(NOW(), INTERVAL 160 HOUR)),
(2, 'manager',  '张建国',     '园区管理', '新增机房 C-F1-01', 'POST', '/api/park/room', '{"roomCode":"C-F1-01"}', '192.168.1.35', 1, 73, DATE_SUB(NOW(), INTERVAL 155 HOUR)),
(5, 'engineer2','陈强',       '工单管理', '接单 WO-009', 'POST', '/api/order/accept', '{"orderId":9}', '192.168.1.43', 1, 44, DATE_SUB(NOW(), INTERVAL 150 HOUR)),
(5, 'engineer2','陈强',       '工单管理', '提交维修记录', 'POST', '/api/order/finish', '{"orderId":17}', '192.168.1.43', 1, 81, DATE_SUB(NOW(), INTERVAL 148 HOUR)),
(1, 'admin',    '系统管理员', '用户管理', '重置用户密码 user2', 'PUT', '/api/system/user/7/password', NULL, '192.168.1.21', 1, 37, DATE_SUB(NOW(), INTERVAL 140 HOUR)),
(2, 'manager',  '张建国',     '网络设备', '删除设备（逻辑删除）', 'DELETE', '/api/device/99', NULL, '192.168.1.35', 0, 29, DATE_SUB(NOW(), INTERVAL 136 HOUR)),
(3, 'engineer', '李明',       '工单管理', '退回工单', 'POST', '/api/order/reject', '{"orderId":36}', '192.168.1.41', 1, 61, DATE_SUB(NOW(), INTERVAL 130 HOUR)),
(7, 'user2',    '赵敏',       '工单管理', '提交报修工单', 'POST', '/api/order', '{"title":"B栋2层会议室WiFi掉线"}', '192.168.1.71', 1, 105, DATE_SUB(NOW(), INTERVAL 126 HOUR)),
(2, 'manager',  '张建国',     '工单管理', '驳回工单', 'POST', '/api/order/audit', '{"orderId":33,"pass":false}', '192.168.1.35', 1, 47, DATE_SUB(NOW(), INTERVAL 120 HOUR)),
(6, 'engineer3','刘伟',       '告警管理', '处理告警 AL-013', 'PUT', '/api/alarm/13/handle', '{"handleRemark":"安全策略误拦截"}', '192.168.1.44', 1, 66, DATE_SUB(NOW(), INTERVAL 110 HOUR)),
(4, 'user',     '王芳',       '工单管理', '取消工单', 'POST', '/api/order/cancel', '{"orderId":35}', '192.168.1.62', 1, 39, DATE_SUB(NOW(), INTERVAL 100 HOUR)),
(1, 'admin',    '系统管理员', '系统管理', '查询操作日志', 'GET', '/api/system/log', '{"page":1,"size":20}', '192.168.1.21', 1, 22, DATE_SUB(NOW(), INTERVAL 96 HOUR)),
(2, 'manager',  '张建国',     '网络设备', '导出设备台账', 'GET', '/api/device/export', NULL, '192.168.1.35', 1, 156, DATE_SUB(NOW(), INTERVAL 90 HOUR)),
(5, 'engineer2','陈强',       '工单管理', '接单 WO-005', 'POST', '/api/order/accept', '{"orderId":5}', '192.168.1.43', 0, 32, DATE_SUB(NOW(), INTERVAL 80 HOUR)),
(3, 'engineer', '李明',       '网络设备', '查询设备详情', 'GET', '/api/device/1', NULL, '192.168.1.41', 1, 18, DATE_SUB(NOW(), INTERVAL 60 HOUR)),
(8, 'user3',    '孙磊',       '工单管理', '提交报修工单', 'POST', '/api/order', '{"title":"C栋1层大厅AP无信号"}', '192.168.1.82', 1, 97, DATE_SUB(NOW(), INTERVAL 48 HOUR)),
(2, 'manager',  '张建国',     '工单管理', '派单给刘伟', 'POST', '/api/order/dispatch', '{"orderId":10,"engineerId":6}', '192.168.1.35', 1, 51, DATE_SUB(NOW(), INTERVAL 24 HOUR));

-- -------------------------------------------------------------
-- 18. 登录日志（40 条）
-- -------------------------------------------------------------
INSERT INTO `login_log` (`user_id`, `username`, `ip`, `browser`, `os`, `status`, `msg`, `login_time`) VALUES
(1, 'admin', '192.168.1.21', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 1 HOUR)),
(2, 'manager', '192.168.1.35', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 2 HOUR)),
(3, 'engineer', '192.168.1.41', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 3 HOUR)),
(4, 'user', '192.168.1.62', 'Chrome 130', 'macOS 14', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 4 HOUR)),
(2, 'manager', '192.168.1.35', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 9 HOUR)),
(3, 'engineer', '192.168.1.41', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 12 HOUR)),
(5, 'engineer2', '192.168.1.43', 'Chrome 129', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 14 HOUR)),
(6, 'engineer3', '192.168.1.44', 'Firefox 132', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 16 HOUR)),
(7, 'user2', '192.168.1.71', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(8, 'user3', '192.168.1.82', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 22 HOUR)),
(NULL, 'test01', '192.168.1.99', 'Chrome 130', 'Windows 11', 0, '用户名或密码错误', DATE_SUB(NOW(), INTERVAL 23 HOUR)),
(1, 'admin', '192.168.1.21', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 26 HOUR)),
(2, 'manager', '192.168.1.35', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 30 HOUR)),
(3, 'engineer', '192.168.1.41', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 34 HOUR)),
(4, 'user', '192.168.1.62', 'Chrome 130', 'macOS 14', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 38 HOUR)),
(5, 'engineer2', '192.168.1.43', 'Chrome 129', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 42 HOUR)),
(6, 'engineer3', '192.168.1.44', 'Firefox 132', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 46 HOUR)),
(NULL, 'user4', '192.168.1.88', 'Chrome 130', 'Windows 11', 0, '账号不存在', DATE_SUB(NOW(), INTERVAL 48 HOUR)),
(1, 'admin', '192.168.1.21', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 50 HOUR)),
(2, 'manager', '192.168.1.35', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 54 HOUR)),
(3, 'engineer', '192.168.1.41', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 58 HOUR)),
(4, 'user', '192.168.1.62', 'Chrome 130', 'macOS 14', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 62 HOUR)),
(7, 'user2', '192.168.1.71', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 66 HOUR)),
(8, 'user3', '192.168.1.82', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 70 HOUR)),
(2, 'manager', '192.168.1.35', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 74 HOUR)),
(5, 'engineer2', '192.168.1.43', 'Chrome 129', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 78 HOUR)),
(3, 'engineer', '192.168.1.41', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 82 HOUR)),
(1, 'admin', '192.168.1.21', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 90 HOUR)),
(4, 'user', '192.168.1.62', 'Chrome 130', 'macOS 14', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 96 HOUR)),
(6, 'engineer3', '192.168.1.44', 'Firefox 132', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 102 HOUR)),
(2, 'manager', '192.168.1.35', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 108 HOUR)),
(3, 'engineer', '192.168.1.41', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 114 HOUR)),
(7, 'user2', '192.168.1.71', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 120 HOUR)),
(5, 'engineer2', '192.168.1.43', 'Chrome 129', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 126 HOUR)),
(8, 'user3', '192.168.1.82', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 132 HOUR)),
(1, 'admin', '192.168.1.21', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 140 HOUR)),
(2, 'manager', '192.168.1.35', 'Edge 130', 'Windows 10', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 148 HOUR)),
(3, 'engineer', '192.168.1.41', 'Chrome 130', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 156 HOUR)),
(4, 'user', '192.168.1.62', 'Chrome 130', 'macOS 14', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 164 HOUR)),
(6, 'engineer3', '192.168.1.44', 'Firefox 132', 'Windows 11', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 172 HOUR));

-- -------------------------------------------------------------
-- 19. 系统配置
-- -------------------------------------------------------------
INSERT INTO `sys_config` (`config_key`, `config_name`, `config_value`, `config_type`, `remark`) VALUES
('system.name',              '系统名称',           '智慧园区网络运维工单系统', 'string',  '显示在登录页与系统标题'),
('system.version',           '系统版本',           '1.0.0',                    'string',  '当前发布版本'),
('park.name',                '园区名称',           '智慧园区',                 'string',  '园区全称'),
('order.auto.close.hours',   '工单自动关闭时长',   '72',                       'number',  '待验收超过该小时数自动关闭，单位小时'),
('order.max.images',         '工单最多上传图片数', '5',                        'number',  '单张不超过 10MB'),
('alarm.notify.enabled',     '告警实时通知',       'true',                     'boolean', '开启后通过 WebSocket 推送'),
('device.offline.threshold', '设备离线判定次数',   '3',                        'number',  '连续 ping 失败次数达到即判离线'),
('statistics.refresh.interval', '大屏刷新间隔秒',  '30',                       'number',  '监控大屏数据刷新周期');

-- -------------------------------------------------------------
-- 20. 运维人员档案
-- -------------------------------------------------------------
INSERT INTO `maintenance_staff` (`user_id`, `staff_no`, `skill_tags`, `service_area`, `staff_level`, `work_status`, `join_date`, `total_orders`, `completed_orders`, `avg_score`, `avg_duration`) VALUES
(3, 'YW2023001', '网络配置,交换路由,光缆熔接', '研发楼A栋', '高级', 2, '2023-04-10', 12, 10, 4.8, 186),
(5, 'YW2023002', '无线调优,网络排障,VLAN管理', '行政楼B栋', '中级', 1, '2023-06-18', 9, 8, 4.7, 205),
(6, 'YW2023003', '服务器运维,硬件维修,UPS维护', '综合楼C栋', '专家', 1, '2022-11-02', 11, 10, 4.9, 240);

-- -------------------------------------------------------------
-- 21. 工单编号规范化：WO + 创建日期 + 当日 3 位序号
-- -------------------------------------------------------------
UPDATE `maintenance_order` SET `order_no` = CONCAT('TMP', `id`);

UPDATE `maintenance_order` o
JOIN (
  SELECT `id`,
         CONCAT('WO', DATE_FORMAT(`create_time`, '%Y%m%d'),
                LPAD(ROW_NUMBER() OVER (PARTITION BY DATE(`create_time`) ORDER BY `id`), 3, '0')) AS `new_no`
  FROM `maintenance_order`
) t ON o.`id` = t.`id`
SET o.`order_no` = t.`new_no`;
