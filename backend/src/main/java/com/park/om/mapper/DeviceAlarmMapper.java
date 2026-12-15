package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.DeviceAlarm;
import com.park.om.vo.AlarmStatsVO;
import com.park.om.vo.ChartItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 设备告警 Mapper
 * 保留第四阶段设备详情所需的 selectByDevice，新增告警统计与并发去重查询。
 */
@Mapper
public interface DeviceAlarmMapper extends BaseMapper<DeviceAlarm> {

    @Select("SELECT * FROM device_alarm WHERE device_id = #{deviceId} ORDER BY alarm_time DESC LIMIT 20")
    List<DeviceAlarm> selectByDevice(@Param("deviceId") Long deviceId);

    /** 并发兜底：同一轮次只能有一条活跃告警 */
    @Select("SELECT * FROM device_alarm WHERE dedup_key = #{dedupKey} LIMIT 1")
    DeviceAlarm selectByDedupKey(@Param("dedupKey") String dedupKey);

    @Select("SELECT COUNT(*) FROM device_alarm WHERE device_id = #{deviceId} AND rule_id = #{ruleId}")
    int countByDeviceRule(@Param("deviceId") Long deviceId, @Param("ruleId") Long ruleId);

    @Select("""
            <script>
            SELECT COUNT(*) AS total,
                   COUNT(CASE WHEN alarm_level = 1 THEN 1 END) AS urgent,
                   COUNT(CASE WHEN alarm_level = 2 THEN 1 END) AS serious,
                   COUNT(CASE WHEN status = 0 THEN 1 END) AS unconfirmed,
                   COUNT(CASE WHEN status = 2 THEN 1 END) AS processing,
                   COUNT(CASE WHEN DATE(first_time) = CURDATE() THEN 1 END) AS todayNew,
                   COUNT(CASE WHEN DATE(recover_time) = CURDATE() THEN 1 END) AS todayRecovered,
                   COUNT(CASE WHEN is_mock = 1 THEN 1 END) AS mockCount
            FROM device_alarm a WHERE 1 = 1
            <if test='engineerId != null'>
              AND EXISTS (SELECT 1 FROM maintenance_order o
                          WHERE o.id = a.order_id AND o.engineer_id = #{engineerId} AND o.deleted = 0)
            </if>
            </script>
            """)
    AlarmStatsVO selectStats(@Param("engineerId") Long engineerId);

    @Select("""
            <script>
            SELECT CAST(alarm_level AS CHAR) AS name, COUNT(*) AS value
            FROM device_alarm a WHERE 1 = 1
            <if test='engineerId != null'>
              AND EXISTS (SELECT 1 FROM maintenance_order o
                          WHERE o.id = a.order_id AND o.engineer_id = #{engineerId} AND o.deleted = 0)
            </if>
            GROUP BY alarm_level ORDER BY alarm_level
            </script>
            """)
    List<ChartItemVO> selectLevelDist(@Param("engineerId") Long engineerId);

    @Select("""
            <script>
            SELECT CAST(alarm_type AS CHAR) AS name, COUNT(*) AS value
            FROM device_alarm a WHERE 1 = 1
            <if test='engineerId != null'>
              AND EXISTS (SELECT 1 FROM maintenance_order o
                          WHERE o.id = a.order_id AND o.engineer_id = #{engineerId} AND o.deleted = 0)
            </if>
            GROUP BY alarm_type ORDER BY alarm_type
            </script>
            """)
    List<ChartItemVO> selectTypeDist(@Param("engineerId") Long engineerId);

    @Select("""
            <script>
            SELECT DATE_FORMAT(first_time, '%m-%d %H:00') AS name, COUNT(*) AS value
            FROM device_alarm a
            WHERE first_time >= DATE_SUB(NOW(), INTERVAL 24 HOUR)
            <if test='engineerId != null'>
              AND EXISTS (SELECT 1 FROM maintenance_order o
                          WHERE o.id = a.order_id AND o.engineer_id = #{engineerId} AND o.deleted = 0)
            </if>
            GROUP BY DATE_FORMAT(first_time, '%m-%d %H:00') ORDER BY name
            </script>
            """)
    List<ChartItemVO> selectHourlyTrend(@Param("engineerId") Long engineerId);

    @Select("""
            <script>
            SELECT COALESCE(b.building_name, '未知楼宇') AS name, COUNT(*) AS value
            FROM device_alarm a LEFT JOIN park_building b ON b.id = a.building_id
            WHERE 1 = 1
            <if test='engineerId != null'>
              AND EXISTS (SELECT 1 FROM maintenance_order o
                          WHERE o.id = a.order_id AND o.engineer_id = #{engineerId} AND o.deleted = 0)
            </if>
            GROUP BY COALESCE(b.building_name, '未知楼宇') ORDER BY value DESC, name LIMIT 6
            </script>
            """)
    List<ChartItemVO> selectBuildingRank(@Param("engineerId") Long engineerId);

    @Select("""
            <script>
            SELECT COALESCE(a.device_name, '未知设备') AS name, COUNT(*) AS value
            FROM device_alarm a WHERE 1 = 1
            <if test='engineerId != null'>
              AND EXISTS (SELECT 1 FROM maintenance_order o
                          WHERE o.id = a.order_id AND o.engineer_id = #{engineerId} AND o.deleted = 0)
            </if>
            GROUP BY a.device_id, a.device_name ORDER BY value DESC, name LIMIT 6
            </script>
            """)
    List<ChartItemVO> selectDeviceRank(@Param("engineerId") Long engineerId);
}
