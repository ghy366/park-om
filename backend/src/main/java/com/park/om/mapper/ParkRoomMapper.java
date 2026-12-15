package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.ParkRoom;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 机房 Mapper
 */
@Mapper
public interface ParkRoomMapper extends BaseMapper<ParkRoom> {

    @Select("SELECT COUNT(*) FROM network_device WHERE room_id = #{roomId} AND deleted = 0")
    long countDevices(@Param("roomId") Long roomId);

    @Select("SELECT * FROM park_room WHERE room_code = #{roomCode} LIMIT 1")
    ParkRoom selectByCodeIncludeDeleted(@Param("roomCode") String roomCode);

    @Update("UPDATE park_room SET deleted = 0 WHERE id = #{id}")
    int restoreById(@Param("id") Long id);
}
