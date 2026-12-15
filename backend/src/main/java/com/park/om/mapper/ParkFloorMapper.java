package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.ParkFloor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 楼层 Mapper
 */
@Mapper
public interface ParkFloorMapper extends BaseMapper<ParkFloor> {

    @Select("SELECT COUNT(*) FROM park_room WHERE floor_id = #{floorId} AND deleted = 0")
    long countRooms(@Param("floorId") Long floorId);

    @Select("SELECT COUNT(*) FROM network_device WHERE floor_id = #{floorId} AND deleted = 0")
    long countDevices(@Param("floorId") Long floorId);

    /**
     * 包含逻辑删除记录查询：同楼宇楼层号不允许重复，已删除记录可复用
     */
    @Select("SELECT * FROM park_floor WHERE building_id = #{buildingId} AND floor_no = #{floorNo} LIMIT 1")
    ParkFloor selectByBuildingAndFloorNoIncludeDeleted(@Param("buildingId") Long buildingId,
                                                       @Param("floorNo") Integer floorNo);

    @Update("UPDATE park_floor SET deleted = 0 WHERE id = #{id}")
    int restoreById(@Param("id") Long id);
}
