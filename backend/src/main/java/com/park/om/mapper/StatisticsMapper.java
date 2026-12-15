package com.park.om.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 数据分析统计 Mapper：基于递归 CTE 生成日期序列，聚合工单/告警趋势
 */
@Mapper
public interface StatisticsMapper {

    /**
     * 近 N 天工单趋势：每日新增 / 完成数
     */
    @Select("""
            WITH RECURSIVE days AS (
                SELECT DATE_SUB(CURDATE(), INTERVAL #{days} - 1 DAY) AS day
                UNION ALL SELECT day + INTERVAL 1 DAY FROM days WHERE day < CURDATE()
            )
            SELECT DATE_FORMAT(days.day, '%m-%d') AS name,
                   (SELECT COUNT(*) FROM maintenance_order o
                     WHERE DATE(o.create_time) = days.day AND o.deleted = 0) AS created,
                   (SELECT COUNT(*) FROM maintenance_order o
                     WHERE DATE(o.finish_time) = days.day AND o.deleted = 0) AS completed
            FROM days ORDER BY days.day
            """)
    List<Map<String, Object>> orderTrend(@Param("days") int days);

    /**
     * 近 N 天告警趋势：每日新增告警数
     */
    @Select("""
            WITH RECURSIVE days AS (
                SELECT DATE_SUB(CURDATE(), INTERVAL #{days} - 1 DAY) AS day
                UNION ALL SELECT day + INTERVAL 1 DAY FROM days WHERE day < CURDATE()
            )
            SELECT DATE_FORMAT(days.day, '%m-%d') AS name,
                   (SELECT COUNT(*) FROM device_alarm a
                     WHERE DATE(a.alarm_time) = days.day) AS value
            FROM days ORDER BY days.day
            """)
    List<Map<String, Object>> alarmTrend(@Param("days") int days);

    /**
     * 故障类型分布（工单口径，fault_type 表无 deleted 列，用 status 过滤）
     */
    @Select("""
            SELECT f.type_name AS name, COUNT(o.id) AS value
            FROM fault_type f
            LEFT JOIN maintenance_order o ON o.fault_type_id = f.id AND o.deleted = 0
            WHERE f.status = 1
            GROUP BY f.id, f.type_name
            ORDER BY value DESC
            LIMIT 8
            """)
    List<Map<String, Object>> faultDistribution();

    /**
     * 工程师绩效排行（完成量 / 平均评分 / 平均修复时长）
     */
    @Select("""
            SELECT u.real_name AS name,
                   ms.completed_orders AS completed,
                   ms.avg_score AS score,
                   ms.avg_duration AS duration
            FROM maintenance_staff ms
            JOIN sys_user u ON u.id = ms.user_id AND u.deleted = 0
            WHERE ms.deleted = 0
            ORDER BY ms.completed_orders DESC
            LIMIT 8
            """)
    List<Map<String, Object>> engineerRank();
}
