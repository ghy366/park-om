package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 告警规则：规则引擎只依赖本实体 + DeviceMetricCollector 抽象，不依赖 MOCK 实现 */
@Data
@TableName("alarm_rule")
public class AlarmRule implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ruleCode;
    private String ruleName;
    /** 1全部设备 2指定设备 3指定楼宇 */
    private Integer monitorScope;
    private String scopeIds;
    private Integer alarmType;
    private Integer alarmLevel;
    private String metricKey;
    private BigDecimal thresholdValue;
    private String thresholdOp;
    private Integer durationCount;
    private Integer recoverCount;
    private Integer enabled;
    private String ruleDesc;
    private String createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
