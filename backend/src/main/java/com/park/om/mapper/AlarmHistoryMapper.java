package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.AlarmHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AlarmHistoryMapper extends BaseMapper<AlarmHistory> {

    @Select("SELECT * FROM alarm_history WHERE alarm_id = #{alarmId} ORDER BY id")
    List<AlarmHistory> selectByAlarm(@Param("alarmId") Long alarmId);
}
