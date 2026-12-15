package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.DeviceStatusLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 设备状态历史 Mapper
 */
@Mapper
public interface DeviceStatusLogMapper extends BaseMapper<DeviceStatusLog> {
}
