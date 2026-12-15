package com.park.om.vo;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class AlarmRuleVO implements Serializable {
    private Long id;
    private String ruleCode;
    private String ruleName;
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

    private String typeLabel;
    private String levelLabel;
    private String metricLabel;
    private String scopeLabel;
}
