package com.park.om.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
import java.io.Serializable;

/** 告警转工单：标题/描述/故障类型不填时由后端从告警自动带入 */
@Data
public class AlarmOrderDTO implements Serializable {
    private Long faultTypeId;
    @Size(max = 100, message = "标题不能超过 100 字")
    private String title;
    @Size(max = 1000, message = "描述不能超过 1000 字")
    private String faultDesc;
    @Size(max = 20, message = "联系电话不能超过 20 位")
    private String reporterPhone;
}
