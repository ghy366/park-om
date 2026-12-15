package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.SysConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface SysConfigMapper extends BaseMapper<SysConfig> {

    @Select("SELECT config_value FROM sys_config WHERE config_key = #{key} LIMIT 1")
    String value(@Param("key") String key);

    @Update("UPDATE sys_config SET config_value = #{value}, update_time = NOW() WHERE config_key = #{key}")
    int setValue(@Param("key") String key, @Param("value") String value);

    @Update("UPDATE sys_config SET config_value = #{value} WHERE config_key = 'alarm.mock.enabled'")
    int setMockEnabled(@Param("value") String value);
}
