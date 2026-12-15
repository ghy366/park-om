package com.park.om.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.io.Serializable;

/** 人工上报告警：来源固定为 2 人工上报，不接受 status / isMock / ruleId */
@Data
public class AlarmManualDTO implements Serializable {
    @NotNull(message = "关联设备不能为空")
    private Long deviceId;
    @NotNull(message = "告警类型不能为空")
    private Integer alarmType;
    @NotNull(message = "告警等级不能为空")
    private Integer alarmLevel;
    @NotBlank(message = "告警标题不能为空")
    @Size(max = 120, message = "告警标题不能超过 120 字")
    private String alarmTitle;
    @Size(max = 500, message = "告警内容不能超过 500 字")
    private String alarmContent;
}
