package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.MaintenanceStaff;
import com.park.om.vo.EngineerOptionVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 运维人员档案 Mapper
 */
@Mapper
public interface MaintenanceStaffMapper extends BaseMapper<MaintenanceStaff> {

    /**
     * 可选工程师列表：以「拥有 ENGINEER 角色的启用用户」为准，
     * 档案表只补充等级/技能/服务区域等信息，档案缺失不影响派单可选性。
     */
    @Select("SELECT u.id AS engineerId, u.real_name AS engineerName, u.username, "
            + "s.staff_no AS staffNo, s.staff_level AS staffLevel, s.work_status AS workStatus, "
            + "s.skill_tags AS skillTags, s.service_area AS serviceArea, "
            + "s.avg_score AS avgScore, s.completed_orders AS completedOrders "
            + "FROM sys_user u "
            + "JOIN sys_user_role ur ON ur.user_id = u.id "
            + "JOIN sys_role r ON r.id = ur.role_id AND r.role_code = 'ENGINEER' AND r.deleted = 0 "
            + "LEFT JOIN maintenance_staff s ON s.user_id = u.id AND s.deleted = 0 "
            + "WHERE u.deleted = 0 AND u.status = 1 "
            + "ORDER BY u.id")
    List<EngineerOptionVO> selectEngineerUsers();

    /**
     * 运维人员完整档案：档案 + 用户信息 + 实时在办工单数
     */
    @Select("""
            SELECT ms.id, ms.user_id AS userId, ms.staff_no AS staffNo, u.real_name AS realName,
                   u.username, u.phone, u.status AS userStatus,
                   ms.skill_tags AS skillTags, ms.service_area AS serviceArea,
                   ms.staff_level AS staffLevel, ms.work_status AS workStatus,
                   ms.total_orders AS totalOrders, ms.completed_orders AS completedOrders,
                   ms.avg_score AS avgScore, ms.avg_duration AS avgDuration,
                   (SELECT COUNT(*) FROM maintenance_order o
                     WHERE o.engineer_id = ms.user_id AND o.status IN (30, 40, 50) AND o.deleted = 0) AS activeOrders
            FROM maintenance_staff ms
            JOIN sys_user u ON u.id = ms.user_id AND u.deleted = 0
            WHERE ms.deleted = 0
            ORDER BY ms.work_status ASC, ms.completed_orders DESC
            """)
    List<Map<String, Object>> selectStaffList();
}
