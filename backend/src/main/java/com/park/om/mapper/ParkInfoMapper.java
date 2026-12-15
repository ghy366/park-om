package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.ParkInfo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 园区基本信息 Mapper
 */
@Mapper
public interface ParkInfoMapper extends BaseMapper<ParkInfo> {
}
