package com.park.om.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

@Data
public class AlarmRuleDTO implements Serializable {
    private Long id;
    @NotBlank(message = "规则名称不能为空")
    @Size(max = 80, message = "规则名称不能超过 80 字")
    private String ruleName;
    /** 1全部设备 2指定设备 3指定楼宇 */
    private Integer monitorScope = 1;
    private String scopeIds;
    @NotNull(message = "告警类型不能为空")
    private Integer alarmType;
    private Integer alarmLevel = 3;
    @NotBlank(message = "监控指标不能为空")
    private String metricKey;
    @NotNull(message = "阈值不能为空")
    private BigDecimal thresholdValue;
    private String thresholdOp = ">=";
    @Min(value = 1, message = "连续异常次数至少 1 次")
    private Integer durationCount = 3;
    @Min(value = 1, message = "连续正常次数至少 1 次")
    private Integer recoverCount = 2;
    private Integer enabled = 1;
    @Size(max = 500, message = "规则说明不能超过 500 字")
    private String ruleDesc;
}
