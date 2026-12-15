package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.NetworkDevice;
import com.park.om.vo.DeviceOrderVO;
import com.park.om.vo.OrderDeviceOptionVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 网络设备 Mapper
 */
@Mapper
public interface NetworkDeviceMapper extends BaseMapper<NetworkDevice> {

    /**
     * 包含逻辑删除记录的编号查询：设备编号全局唯一，已删除档案不允许复用
     */
    @Select("SELECT * FROM network_device WHERE device_code = #{deviceCode} LIMIT 1")
    NetworkDevice selectByCodeIncludeDeleted(@Param("deviceCode") String deviceCode);

    /**
     * IP 重复校验（排除已逻辑删除与自身）
     */
    @Select("SELECT COUNT(*) FROM network_device WHERE deleted = 0 AND ip_address = #{ip} "
            + "AND (#{excludeId} IS NULL OR id <> #{excludeId})")
    long countByIp(@Param("ip") String ip, @Param("excludeId") Long excludeId);

    /**
     * MAC 重复校验
     */
    @Select("SELECT COUNT(*) FROM network_device WHERE deleted = 0 AND mac_address = #{mac} "
            + "AND (#{excludeId} IS NULL OR id <> #{excludeId})")
    long countByMac(@Param("mac") String mac, @Param("excludeId") Long excludeId);

    /**
     * 全局状态统计
     */
    @Select("SELECT COUNT(*) AS total, "
            + "COALESCE(SUM(status = 1), 0) AS online, "
            + "COALESCE(SUM(status = 0), 0) AS offline, "
            + "COALESCE(SUM(status = 2), 0) AS fault, "
            + "COALESCE(SUM(status = 3), 0) AS maintenance "
            + "FROM network_device WHERE deleted = 0")
    Map<String, Object> selectStatusStats();

    /**
     * 按设备类型统计台数
     */
    @Select("SELECT t.type_name AS name, t.type_code AS code, COUNT(d.id) AS value "
            + "FROM device_type t "
            + "LEFT JOIN network_device d ON d.device_type_id = t.id AND d.deleted = 0 "
            + "WHERE t.status = 1 "
            + "GROUP BY t.id, t.type_name, t.type_code, t.sort ORDER BY t.sort")
    List<Map<String, Object>> countByType();

    /**
     * 按楼宇统计台数
     */
    @Select("SELECT b.building_name AS name, COUNT(d.id) AS value "
            + "FROM park_building b "
            + "LEFT JOIN network_device d ON d.building_id = b.id AND d.deleted = 0 "
            + "WHERE b.deleted = 0 "
            + "GROUP BY b.id, b.building_name ORDER BY b.id")
    List<Map<String, Object>> countByBuilding();

    /**
     * 查询某设备的关联工单
     */
    @Select("SELECT id, order_no AS orderNo, title, status, priority, reporter_name AS reporterName, "
            + "engineer_name AS engineerName, create_time AS createTime, finish_time AS finishTime, "
            + "finish_desc AS finishDesc FROM maintenance_order "
            + "WHERE device_id = #{deviceId} AND deleted = 0 ORDER BY create_time DESC LIMIT 20")
    List<DeviceOrderVO> selectOrdersByDevice(@Param("deviceId") Long deviceId);

    /**
     * 未完结工单数：设备删除前校验，避免工单指向已删除设备
     */
    @Select("SELECT COUNT(*) FROM maintenance_order WHERE device_id = #{deviceId} AND deleted = 0 "
            + "AND status NOT IN (60, 70, 80, 90)")
    long countUnfinishedOrders(@Param("deviceId") Long deviceId);

    /**
     * 报修可选设备（带位置），keyword 为空时返回全部（限量）
     */
    @Select("<script>"
            + "SELECT d.id, d.device_code AS deviceCode, d.device_name AS deviceName, "
            + "d.ip_address AS ipAddress, d.status, "
            + "b.building_name AS buildingName, f.floor_name AS floorName, r.room_name AS roomName "
            + "FROM network_device d "
            + "LEFT JOIN park_building b ON b.id = d.building_id AND b.deleted = 0 "
            + "LEFT JOIN park_floor f ON f.id = d.floor_id AND f.deleted = 0 "
            + "LEFT JOIN park_room r ON r.id = d.room_id AND r.deleted = 0 "
            + "WHERE d.deleted = 0 "
            + "<if test='keyword != null and keyword != \"\"'>"
            + "AND (d.device_code LIKE CONCAT('%', #{keyword}, '%') "
            + "OR d.device_name LIKE CONCAT('%', #{keyword}, '%') "
            + "OR d.ip_address LIKE CONCAT('%', #{keyword}, '%')) "
            + "</if>"
            + "ORDER BY d.id LIMIT 50"
            + "</script>")
    List<OrderDeviceOptionVO> selectOrderDeviceOptions(@Param("keyword") String keyword);
}
