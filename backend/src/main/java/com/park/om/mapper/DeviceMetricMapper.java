package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.DeviceMetric;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface DeviceMetricMapper extends BaseMapper<DeviceMetric> {

    @Select("SELECT * FROM device_metric WHERE device_id = #{deviceId} ORDER BY id DESC LIMIT #{limit}")
    List<DeviceMetric> selectRecentByDevice(@Param("deviceId") Long deviceId, @Param("limit") int limit);
}
