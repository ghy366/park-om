package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.AlarmRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AlarmRuleMapper extends BaseMapper<AlarmRule> {

    @Select("SELECT * FROM alarm_rule WHERE deleted = 0 AND enabled = 1 ORDER BY id")
    List<AlarmRule> selectEnabled();

    @Select("SELECT * FROM alarm_rule WHERE rule_code = #{ruleCode} AND deleted = 0 LIMIT 1")
    AlarmRule selectByCode(@Param("ruleCode") String ruleCode);
}
