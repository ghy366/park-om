package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.ParkBuilding;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 楼宇 Mapper
 */
@Mapper
public interface ParkBuildingMapper extends BaseMapper<ParkBuilding> {

    @Select("SELECT COUNT(*) FROM park_floor WHERE building_id = #{buildingId} AND deleted = 0")
    long countFloors(@Param("buildingId") Long buildingId);

    @Select("SELECT COUNT(*) FROM park_room WHERE building_id = #{buildingId} AND deleted = 0")
    long countRooms(@Param("buildingId") Long buildingId);

    @Select("SELECT COUNT(*) FROM network_device WHERE building_id = #{buildingId} AND deleted = 0")
    long countDevices(@Param("buildingId") Long buildingId);

    /**
     * 包含逻辑删除记录的唯一性查询：用于复用已删除档案的编号，避免唯一索引冲突
     */
    @Select("SELECT * FROM park_building WHERE building_code = #{code} LIMIT 1")
    ParkBuilding selectByCodeIncludeDeleted(@Param("code") String code);

    /**
     * 重算楼层数（楼层增删后调用）
     */
    @Update("UPDATE park_building SET floors_count = "
            + "(SELECT COUNT(*) FROM park_floor WHERE building_id = #{buildingId} AND deleted = 0) "
            + "WHERE id = #{buildingId}")
    int refreshFloorsCount(@Param("buildingId") Long buildingId);

    /**
     * 恢复已逻辑删除的楼宇档案（同编号重新建档时复用，避免唯一索引冲突）
     */
    @Update("UPDATE park_building SET deleted = 0 WHERE id = #{id}")
    int restoreById(@Param("id") Long id);
}
