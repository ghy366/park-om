package com.park.om.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 修改报修信息
 * <p>
 * 只允许在「待审核」状态修改，且只能改报修内容本身，
 * 不允许通过该接口修改状态、工程师、审核结果。
 */
@Data
public class OrderUpdateDTO implements Serializable {

    @NotBlank(message = "故障标题不能为空")
    @Size(max = 100, message = "故障标题不能超过 100 字")
    private String title;

    @NotNull(message = "故障类型不能为空")
    private Long faultTypeId;

    @NotBlank(message = "故障描述不能为空")
    @Size(max = 1000, message = "故障描述不能超过 1000 字")
    private String faultDesc;

    @NotNull(message = "故障发生时间不能为空")
    private LocalDateTime faultTime;

    @NotNull(message = "请选择关联设备")
    private Long deviceId;

    @Size(max = 2000, message = "图片地址过长")
    private String faultImages;

    @Size(max = 20, message = "联系电话不能超过 20 位")
    private String reporterPhone;
}
