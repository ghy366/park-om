-- =============================================================
-- 智慧园区网络运维工单系统
-- 演示用户数据扩充（适配本系统表结构，可重复执行）
--
-- 数据来源说明：
-- 参考 GitHub 上同类「校园报修 / 运维工单」项目（Spring Boot + Vue）的角色模型
-- （管理员 / 维修人员 / 报修人），这些项目的初始化数据多为 3 个演示账号，
-- 且字段为 nick_name、学号、H2 内存库等，与本系统 sys_user 结构、BCrypt 密码不兼容，
-- 因此不能直接导入原 SQL，这里按本系统表结构适配生成园区场景数据。
--
-- 约定：
--   1. 所有新增账号初始密码统一为 123456（与现有演示账号一致，BCrypt 哈希复用）
--   2. username / user_id / staff_no 均有唯一索引，重复执行不会产生重复数据
--   3. 只新增数据，不修改、不删除任何现有账号
-- =============================================================

USE `park_om`;

-- -------------------------------------------------------------
-- 1. 园区管理员（2 人）
-- -------------------------------------------------------------
INSERT IGNORE INTO `sys_user`
(`username`,`password`,`real_name`,`phone`,`email`,`dept_name`,`status`,`remark`,`create_time`,`update_time`,`deleted`) VALUES
('manager2','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','李文博','13800002001','manager2@park-om.com','园区管理部',1,'演示数据：园区管理员',DATE_SUB(NOW(), INTERVAL 90 DAY),NOW(),0),
('manager3','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','周雅琴','13800002002','manager3@park-om.com','园区管理部',1,'演示数据：园区管理员',DATE_SUB(NOW(), INTERVAL 85 DAY),NOW(),0);

-- -------------------------------------------------------------
-- 2. 运维工程师（12 人）
-- -------------------------------------------------------------
INSERT IGNORE INTO `sys_user`
(`username`,`password`,`real_name`,`phone`,`email`,`dept_name`,`status`,`remark`,`create_time`,`update_time`,`deleted`) VALUES
('engineer4','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','王海涛','13800002011','engineer4@park-om.com','网络运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 80 DAY),NOW(),0),
('engineer5','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','张伟','13800002012','engineer5@park-om.com','网络运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 78 DAY),NOW(),0),
('engineer6','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','李娜','13800002013','engineer6@park-om.com','无线运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 76 DAY),NOW(),0),
('engineer7','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','赵鹏','13800002014','engineer7@park-om.com','网络运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 72 DAY),NOW(),0),
('engineer8','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','孙浩','13800002015','engineer8@park-om.com','设备运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 70 DAY),NOW(),0),
('engineer9','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','周敏','13800002016','engineer9@park-om.com','设备运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 66 DAY),NOW(),0),
('engineer10','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','吴磊','13800002017','engineer10@park-om.com','弱电运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 64 DAY),NOW(),0),
('engineer11','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','郑凯','13800002018','engineer11@park-om.com','网络安全组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 60 DAY),NOW(),0),
('engineer12','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','冯雪','13800002019','engineer12@park-om.com','无线运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 55 DAY),NOW(),0),
('engineer13','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','陈晨','13800002020','engineer13@park-om.com','设备运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 50 DAY),NOW(),0),
('engineer14','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','褚明','13800002021','engineer14@park-om.com','综合运维组',1,'演示数据：运维工程师（休假中）',DATE_SUB(NOW(), INTERVAL 45 DAY),NOW(),0),
('engineer15','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','卫东','13800002022','engineer15@park-om.com','综合运维组',1,'演示数据：运维工程师',DATE_SUB(NOW(), INTERVAL 40 DAY),NOW(),0);

-- -------------------------------------------------------------
-- 3. 园区企业普通用户（25 人）
-- -------------------------------------------------------------
INSERT IGNORE INTO `sys_user`
(`username`,`password`,`real_name`,`phone`,`email`,`dept_name`,`status`,`remark`,`create_time`,`update_time`,`deleted`) VALUES
('user4','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','林晓雨','13800002031','user4@park-om.com','研发一部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 38 DAY),NOW(),0),
('user5','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','何俊','13800002032','user5@park-om.com','研发一部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 36 DAY),NOW(),0),
('user6','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','高媛','13800002033','user6@park-om.com','研发二部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 35 DAY),NOW(),0),
('user7','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','罗成','13800002034','user7@park-om.com','研发二部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 34 DAY),NOW(),0),
('user8','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','梁静','13800002035','user8@park-om.com','行政部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 33 DAY),NOW(),0),
('user9','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','宋涛','13800002036','user9@park-om.com','行政部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 32 DAY),NOW(),0),
('user10','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','唐薇','13800002037','user10@park-om.com','财务部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 31 DAY),NOW(),0),
('user11','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','许峰','13800002038','user11@park-om.com','财务部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 30 DAY),NOW(),0),
('user12','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','韩雪','13800002039','user12@park-om.com','人力资源部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 29 DAY),NOW(),0),
('user13','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','邓超','13800002040','user13@park-om.com','市场部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 28 DAY),NOW(),0),
('user14','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','曹颖','13800002041','user14@park-om.com','市场部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 27 DAY),NOW(),0),
('user15','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','彭飞','13800002042','user15@park-om.com','客服中心',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 26 DAY),NOW(),0),
('user16','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','曾丽','13800002043','user16@park-om.com','客服中心',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 25 DAY),NOW(),0),
('user17','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','肖然','13800002044','user17@park-om.com','安保部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 24 DAY),NOW(),0),
('user18','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','田甜','13800002045','user18@park-om.com','资产管理部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 23 DAY),NOW(),0),
('user19','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','董浩','13800002046','user19@park-om.com','资产管理部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 22 DAY),NOW(),0),
('user20','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','袁莉','13800002047','user20@park-om.com','物业管理部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 21 DAY),NOW(),0),
('user21','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','潘伟','13800002048','user21@park-om.com','物业管理部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 20 DAY),NOW(),0),
('user22','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','蒋雯','13800002049','user22@park-om.com','研发三部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 19 DAY),NOW(),0),
('user23','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','蔡明','13800002050','user23@park-om.com','研发三部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 18 DAY),NOW(),0),
('user24','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','余静','13800002051','user24@park-om.com','测试中心',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 17 DAY),NOW(),0),
('user25','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','杜鹏','13800002052','user25@park-om.com','测试中心',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 16 DAY),NOW(),0),
('user26','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','叶芳','13800002053','user26@park-om.com','法务部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 15 DAY),NOW(),0),
('user27','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','程亮','13800002054','user27@park-om.com','采购部',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 14 DAY),NOW(),0),
('user28','$2a$10$nsFYwAVAFnKuPl8fJIlMhOAW1tuiJ76TrQBHaGa.P.tXb2HEDBO/W','苏晴','13800002055','user28@park-om.com','园区服务中心',1,'演示数据：园区企业员工',DATE_SUB(NOW(), INTERVAL 13 DAY),NOW(),0);

-- -------------------------------------------------------------
-- 4. 角色绑定（按 role_code 关联，重复执行自动跳过）
-- -------------------------------------------------------------
INSERT INTO `sys_user_role` (`user_id`, `role_id`)
SELECT u.`id`, r.`id`
FROM `sys_user` u
JOIN `sys_role` r ON r.`role_code` = 'MANAGER' AND r.`deleted` = 0
WHERE u.`username` IN ('manager2','manager3')
  AND NOT EXISTS (SELECT 1 FROM `sys_user_role` ur WHERE ur.`user_id` = u.`id` AND ur.`role_id` = r.`id`);

INSERT INTO `sys_user_role` (`user_id`, `role_id`)
SELECT u.`id`, r.`id`
FROM `sys_user` u
JOIN `sys_role` r ON r.`role_code` = 'ENGINEER' AND r.`deleted` = 0
WHERE u.`username` IN ('engineer4','engineer5','engineer6','engineer7','engineer8','engineer9',
                       'engineer10','engineer11','engineer12','engineer13','engineer14','engineer15')
  AND NOT EXISTS (SELECT 1 FROM `sys_user_role` ur WHERE ur.`user_id` = u.`id` AND ur.`role_id` = r.`id`);

INSERT INTO `sys_user_role` (`user_id`, `role_id`)
SELECT u.`id`, r.`id`
FROM `sys_user` u
JOIN `sys_role` r ON r.`role_code` = 'USER' AND r.`deleted` = 0
WHERE u.`username` IN ('user4','user5','user6','user7','user8','user9','user10','user11','user12','user13',
                       'user14','user15','user16','user17','user18','user19','user20','user21','user22','user23',
                       'user24','user25','user26','user27','user28')
  AND NOT EXISTS (SELECT 1 FROM `sys_user_role` ur WHERE ur.`user_id` = u.`id` AND ur.`role_id` = r.`id`);

-- -------------------------------------------------------------
-- 5. 运维人员档案（12 名新工程师，工号 YW2024001 ~ YW2024012）
--    work_status：1空闲 2忙碌 3休假 0离职
-- -------------------------------------------------------------
INSERT INTO `maintenance_staff`
(`user_id`,`staff_no`,`skill_tags`,`service_area`,`staff_level`,`work_status`,`join_date`,
 `total_orders`,`completed_orders`,`avg_score`,`avg_duration`)
SELECT u.`id`, t.`staff_no`, t.`skill_tags`, t.`service_area`, t.`staff_level`, t.`work_status`,
       t.`join_date`, t.`total_orders`, t.`completed_orders`, t.`avg_score`, t.`avg_duration`
FROM (
  SELECT 'engineer4' AS username, 'YW2024001' AS staff_no, '网络配置,交换路由,光缆熔接' AS skill_tags,
         '研发楼A栋' AS service_area, '高级' AS staff_level, 1 AS work_status, '2021-03-15' AS join_date,
         46 AS total_orders, 42 AS completed_orders, 4.8 AS avg_score, 165 AS avg_duration
  UNION ALL SELECT 'engineer5','YW2024002','网络排障,VLAN管理,防火墙','研发楼A栋,行政楼B栋','中级',1,'2022-07-01',33,30,4.6,182
  UNION ALL SELECT 'engineer6','YW2024003','无线调优,AP运维,信号覆盖','行政楼B栋','高级',1,'2020-11-20',51,47,4.9,150
  UNION ALL SELECT 'engineer7','YW2024004','交换路由,链路聚合,网络割接','综合楼C栋','中级',2,'2022-02-14',28,24,4.5,210
  UNION ALL SELECT 'engineer8','YW2024005','服务器运维,虚拟化,UPS维护','综合楼C栋','专家',1,'2019-06-08',62,58,4.9,240
  UNION ALL SELECT 'engineer9','YW2024006','硬件维修,备件管理,设备巡检','研发楼A栋','初级',1,'2023-04-10',17,14,4.4,195
  UNION ALL SELECT 'engineer10','YW2024007','综合布线,弱电施工,机柜整理','行政楼B栋,综合楼C栋','中级',1,'2021-09-01',36,32,4.6,225
  UNION ALL SELECT 'engineer11','YW2024008','防火墙,入侵检测,VPN配置','全园区','高级',2,'2020-03-23',44,40,4.8,175
  UNION ALL SELECT 'engineer12','YW2024009','无线控制器,射频优化,漫游调优','研发楼A栋,综合楼C栋','中级',1,'2022-10-12',25,22,4.5,188
  UNION ALL SELECT 'engineer13','YW2024010','视频监控,门禁系统,安防设备','全园区','中级',1,'2021-12-05',31,27,4.7,205
  UNION ALL SELECT 'engineer14','YW2024011','机房环境,精密空调,动力监控','综合楼C栋','高级',3,'2020-08-17',39,35,4.7,230
  UNION ALL SELECT 'engineer15','YW2024012','网络自动化,脚本运维,监控告警','全园区','初级',1,'2024-01-08',12,10,4.3,160
) t
JOIN `sys_user` u ON u.`username` = t.`username` AND u.`deleted` = 0
WHERE NOT EXISTS (SELECT 1 FROM `maintenance_staff` s WHERE s.`user_id` = u.`id`);

-- -------------------------------------------------------------
-- 6. 校验
-- -------------------------------------------------------------
SELECT r.`role_code` AS 角色, COUNT(DISTINCT u.`id`) AS 人数
FROM `sys_role` r
LEFT JOIN `sys_user_role` ur ON ur.`role_id` = r.`id`
LEFT JOIN `sys_user` u ON u.`id` = ur.`user_id` AND u.`deleted` = 0
WHERE r.`deleted` = 0
GROUP BY r.`role_code` ORDER BY r.`id`;

SELECT '用户总数' AS 项目, COUNT(*) AS 数量 FROM `sys_user` WHERE `deleted` = 0
UNION ALL SELECT '运维档案数', COUNT(*) FROM `maintenance_staff` WHERE `deleted` = 0
UNION ALL SELECT '演示扩充账号', COUNT(*) FROM `sys_user`
          WHERE `username` IN ('manager2','manager3','engineer4','engineer5','engineer6','engineer7',
                               'engineer8','engineer9','engineer10','engineer11','engineer12','engineer13',
                               'engineer14','engineer15','user4','user5','user6','user7','user8','user9',
                               'user10','user11','user12','user13','user14','user15','user16','user17',
                               'user18','user19','user20','user21','user22','user23','user24','user25',
                               'user26','user27','user28');
